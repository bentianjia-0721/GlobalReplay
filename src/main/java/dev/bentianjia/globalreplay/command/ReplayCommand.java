package dev.bentianjia.globalreplay.command;

import dev.bentianjia.globalreplay.config.ReplayConfig;
import dev.bentianjia.globalreplay.i18n.Messages;
import dev.bentianjia.globalreplay.i18n.Messages.Key;
import dev.bentianjia.globalreplay.replay.ReplaySessionManager;
import dev.bentianjia.globalreplay.storage.ReplayStorage;
import dev.bentianjia.globalreplay.util.TimeFormats;
import dev.bentianjia.globalreplay.util.WorldKeys;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Supplier;

public final class ReplayCommand implements TabExecutor {
    private final ReplaySessionManager sessions;
    private final ReplayStorage storage;
    private final Supplier<ReplayConfig> configSupplier;
    private final Runnable reloadAction;

    public ReplayCommand(ReplaySessionManager sessions, ReplayStorage storage, Supplier<ReplayConfig> configSupplier, Runnable reloadAction) {
        this.sessions = sessions;
        this.storage = storage;
        this.configSupplier = configSupplier;
        this.reloadAction = reloadAction;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            sendHelp(sender, label);
            return true;
        }

        String subCommand = args[0].toLowerCase(Locale.ROOT);
        return switch (subCommand) {
            case "enter" -> enter(sender, args);
            case "pause" -> playerOnly(sender, player -> sessions.session(player).ifPresentOrElse(
                    session -> session.togglePause(player),
                    () -> Messages.send(config(), player, Key.NOT_IN_REPLAY)
            ));
            case "speed" -> speed(sender, args);
            case "goto" -> gotoTime(sender, args);
            case "focus" -> focus(sender, args);
            case "exit" -> playerOnly(sender, sessions::exit);
            case "list" -> list(sender, args);
            case "reload" -> reload(sender);
            default -> {
                sendHelp(sender, label);
                yield true;
            }
        };
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return filter(args[0], List.of("enter", "pause", "speed", "goto", "focus", "exit", "list", "reload"));
        }

        if (args.length == 2 && (args[0].equalsIgnoreCase("enter") || args[0].equalsIgnoreCase("list"))) {
            return filter(args[1], dimensions());
        }

        if (args.length == 2 && args[0].equalsIgnoreCase("speed")) {
            return filter(args[1], List.of("0.5", "1", "2", "4"));
        }

        if (args.length == 3 && args[0].equalsIgnoreCase("enter")) {
            return List.of(LocalDateTime.now().format(TimeFormats.COMMAND_TIME));
        }

        if (args.length == 4 && args[0].equalsIgnoreCase("enter")) {
            return filter(args[3], targetSuggestions());
        }

        if (args.length == 2 && args[0].equalsIgnoreCase("goto")) {
            return List.of(LocalDateTime.now().format(TimeFormats.COMMAND_TIME));
        }

        if (args.length == 2 && args[0].equalsIgnoreCase("focus")) {
            return filter(args[1], targetSuggestions());
        }

        return Collections.emptyList();
    }

    private boolean enter(CommandSender sender, String[] args) {
        if (args.length < 3 || args.length > 4) {
            Messages.send(config(), sender, Key.USAGE_ENTER);
            return true;
        }

        return playerOnly(sender, player -> {
            Optional<LocalDateTime> time = TimeFormats.parseCommandTime(args[2]);
            if (time.isEmpty()) {
                Messages.send(config(), player, Key.TIME_FORMAT_ENTER);
                return;
            }

            String focusPlayer = args.length == 4 ? args[3] : null;
            sessions.enter(player, args[1], time.get(), focusPlayer);
        });
    }

    private boolean speed(CommandSender sender, String[] args) {
        if (args.length != 2) {
            Messages.send(config(), sender, Key.USAGE_SPEED);
            return true;
        }

        return playerOnly(sender, player -> {
            double speed;
            try {
                speed = Double.parseDouble(args[1]);
            } catch (NumberFormatException exception) {
                Messages.send(config(), player, Key.SPEED_VALUES);
                return;
            }

            if (!List.of(0.5D, 1.0D, 2.0D, 4.0D).contains(speed)) {
                Messages.send(config(), player, Key.SPEED_VALUES);
                return;
            }

            sessions.session(player).ifPresentOrElse(
                    session -> session.setSpeed(player, speed),
                    () -> Messages.send(config(), player, Key.NOT_IN_REPLAY)
            );
        });
    }

    private boolean gotoTime(CommandSender sender, String[] args) {
        if (args.length != 2) {
            Messages.send(config(), sender, Key.USAGE_GOTO);
            return true;
        }

        return playerOnly(sender, player -> {
            Optional<LocalDateTime> time = TimeFormats.parseCommandTime(args[1]);
            if (time.isEmpty()) {
                Messages.send(config(), player, Key.TIME_FORMAT_GOTO);
                return;
            }

            sessions.session(player).ifPresentOrElse(
                    session -> session.gotoTime(player, time.get()),
                    () -> Messages.send(config(), player, Key.NOT_IN_REPLAY)
            );
        });
    }

    private boolean focus(CommandSender sender, String[] args) {
        if (args.length != 2) {
            Messages.send(config(), sender, Key.USAGE_FOCUS);
            return true;
        }

        return playerOnly(sender, player -> sessions.session(player).ifPresentOrElse(session -> {
            if (!session.focus(player, args[1])) {
                Messages.send(config(), player, Key.PLAYER_NOT_FOUND, args[1]);
            }
        }, () -> Messages.send(config(), player, Key.NOT_IN_REPLAY)));
    }

    private boolean list(CommandSender sender, String[] args) {
        String dimension = args.length >= 2 ? args[1] : null;

        try {
            if (dimension != null) {
                sendShardList(sender, dimension);
                return true;
            }

            List<String> dimensions = dimensions();
            if (dimensions.isEmpty()) {
                Messages.send(config(), sender, Key.NO_LOADED_DIMENSIONS);
                return true;
            }

            for (String candidate : dimensions) {
                sendShardList(sender, candidate);
            }
        } catch (IOException exception) {
            Messages.send(config(), sender, Key.LIST_FAILED);
        }
        return true;
    }

    private boolean reload(CommandSender sender) {
        if (!sender.hasPermission("globalreplay.admin")) {
            Messages.send(config(), sender, Key.NO_RELOAD_PERMISSION);
            return true;
        }

        reloadAction.run();
        Messages.send(config(), sender, Key.CONFIG_RELOADED);
        return true;
    }

    private void sendShardList(CommandSender sender, String dimension) throws IOException {
        List<String> shards = storage.listShardNames(dimension);
        if (shards.isEmpty()) {
            Messages.send(config(), sender, Key.NO_REPLAY_FILES, dimension);
            return;
        }

        Messages.send(config(), sender, Key.SHARD_HEADER, dimension);
        for (String shard : shards) {
            sender.sendMessage("  §7- §f" + shard);
        }
    }

    private boolean playerOnly(CommandSender sender, PlayerAction action) {
        if (!(sender instanceof Player player)) {
            Messages.send(config(), sender, Key.PLAYER_ONLY);
            return true;
        }
        action.run(player);
        return true;
    }

    private void sendHelp(CommandSender sender, String label) {
        Messages.send(config(), sender, Key.HELP_TITLE);
        sender.sendMessage(config().message(Messages.raw(sender, Key.HELP_ENTER).replace("/replay", "/" + label)));
        sender.sendMessage(config().message(Messages.raw(sender, Key.HELP_PAUSE).replace("/replay", "/" + label)));
        sender.sendMessage(config().message(Messages.raw(sender, Key.HELP_SPEED).replace("/replay", "/" + label)));
        sender.sendMessage(config().message(Messages.raw(sender, Key.HELP_GOTO).replace("/replay", "/" + label)));
        sender.sendMessage(config().message(Messages.raw(sender, Key.HELP_FOCUS).replace("/replay", "/" + label)));
        sender.sendMessage(config().message(Messages.raw(sender, Key.HELP_EXIT).replace("/replay", "/" + label)));
        sender.sendMessage(config().message(Messages.raw(sender, Key.HELP_LIST).replace("/replay", "/" + label)));
        sender.sendMessage(config().message(Messages.raw(sender, Key.HELP_RELOAD).replace("/replay", "/" + label)));
    }

    private ReplayConfig config() {
        return configSupplier.get();
    }

    private static List<String> dimensions() {
        List<String> dimensions = new ArrayList<>();
        for (World world : Bukkit.getWorlds()) {
            dimensions.add(WorldKeys.fromWorld(world));
        }
        dimensions.addAll(Arrays.asList("overworld", "nether", "the_end"));
        return dimensions.stream().distinct().sorted().toList();
    }

    private static List<String> targetSuggestions() {
        List<String> suggestions = new ArrayList<>(List.of("me", "self", "@s"));
        suggestions.addAll(Bukkit.getOnlinePlayers().stream().map(Player::getName).toList());
        return suggestions;
    }

    private static List<String> filter(String prefix, List<String> candidates) {
        String lowerPrefix = prefix.toLowerCase(Locale.ROOT);
        return candidates.stream()
                .filter(candidate -> candidate.toLowerCase(Locale.ROOT).startsWith(lowerPrefix))
                .toList();
    }

    @FunctionalInterface
    private interface PlayerAction {
        void run(Player player);
    }
}

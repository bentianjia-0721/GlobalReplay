package dev.bentianjia.globalreplay.replay;

import dev.bentianjia.globalreplay.config.ReplayConfig;
import dev.bentianjia.globalreplay.i18n.Messages;
import dev.bentianjia.globalreplay.i18n.Messages.Key;
import dev.bentianjia.globalreplay.storage.RecordType;
import dev.bentianjia.globalreplay.storage.ReplayRecord;
import dev.bentianjia.globalreplay.storage.ReplayStorage;
import dev.bentianjia.globalreplay.util.TimeFormats;
import dev.bentianjia.globalreplay.util.WorldKeys;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.GameRule;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.stream.Collectors;

public final class ReplaySessionManager {
    private static final long TEMP_CACHE_IDLE_DELETE_TICKS = 20L * 60L * 5L;

    private final JavaPlugin plugin;
    private final ReplayStorage storage;
    private final SkinService skinService;
    private final ReplayNpcFactory npcFactory;
    private final Map<UUID, ReplaySession> sessions = new ConcurrentHashMap<>();
    private ReplayConfig config;

    public ReplaySessionManager(JavaPlugin plugin, ReplayStorage storage, ReplayConfig config) {
        this.plugin = plugin;
        this.storage = storage;
        this.skinService = new SkinService(plugin);
        this.npcFactory = new ReplayNpcFactory(plugin);
        this.config = config;
    }

    public void reload(ReplayConfig config) {
        this.config = config;
        this.npcFactory.reloadAvailability();
    }

    public boolean isInReplay(UUID playerId) {
        return sessions.containsKey(playerId);
    }

    public boolean isReplayWorld(World world) {
        return sessions.values().stream().anyMatch(session -> session.replayWorld().equals(world));
    }

    public Optional<ReplaySession> session(Player player) {
        return Optional.ofNullable(sessions.get(player.getUniqueId()));
    }

    public void enter(Player player, String dimension, LocalDateTime time, String focusPlayer) {
        if (!player.hasPermission("globalreplay.enter")) {
            Messages.send(config, player, Key.NO_ENTER_PERMISSION);
            return;
        }
        if (sessions.containsKey(player.getUniqueId())) {
            Messages.send(config, player, Key.ALREADY_IN_REPLAY);
            return;
        }

        Messages.send(config, player, Key.DECOMPRESSING);
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            List<ReplayRecord> records;
            try {
                records = new ArrayList<>(storage.readShard(dimension, time));
                records.addAll(storage.readShard("_server", time));
            } catch (IOException exception) {
                plugin.getLogger().log(Level.WARNING, "Failed to load replay shard", exception);
                Bukkit.getScheduler().runTask(plugin, () -> Messages.send(config, player, Key.READ_FAILED));
                return;
            }

            Map<UUID, List<SkinTextures>> skins = prefetchSkins(records);
            Bukkit.getScheduler().runTask(plugin, () -> createSession(player, dimension, time, records, skins, focusPlayer));
        });
    }

    public void exit(Player player) {
        ReplaySession session = sessions.remove(player.getUniqueId());
        if (session == null) {
            Messages.send(config, player, Key.NOT_IN_REPLAY);
            return;
        }

        World replayWorld = session.replayWorld();
        LocalDateTime startTime = session.startTime();
        String dimension = session.dimension();
        session.stop(true);
        Bukkit.unloadWorld(replayWorld, false);

        storage.deleteTempShardLater(dimension, startTime, TEMP_CACHE_IDLE_DELETE_TICKS);
        storage.deleteTempShardLater("_server", startTime, TEMP_CACHE_IDLE_DELETE_TICKS);
        Messages.send(config, player, Key.EXITED_CACHE);
    }

    public void shutdown() {
        List<UUID> active = new ArrayList<>(sessions.keySet());
        for (UUID playerId : active) {
            ReplaySession session = sessions.remove(playerId);
            if (session == null) {
                continue;
            }
            World replayWorld = session.replayWorld();
            session.stop(true);
            Bukkit.unloadWorld(replayWorld, false);
        }
    }

    private void createSession(
            Player player,
            String dimension,
            LocalDateTime time,
            List<ReplayRecord> records,
            Map<UUID, List<SkinTextures>> skins,
            String focusPlayer
    ) {
        if (!player.isOnline()) {
            return;
        }

        Messages.send(config, player, Key.DECOMPLETE);
        Optional<World> sourceWorld = WorldKeys.findWorld(dimension);
        if (sourceWorld.isEmpty()) {
            Messages.send(config, player, Key.UNKNOWN_DIMENSION, dimension);
            return;
        }

        String worldName = "globalreplay_" + player.getUniqueId().toString().substring(0, 8) + "_" + System.currentTimeMillis();
        WorldCreator creator = new WorldCreator(worldName)
                .environment(sourceWorld.get().getEnvironment())
                .seed(sourceWorld.get().getSeed())
                .generateStructures(false);
        World replayWorld = Bukkit.createWorld(creator);
        if (replayWorld == null) {
            Messages.send(config, player, Key.WORLD_CREATE_FAILED);
            return;
        }

        configureReplayWorld(replayWorld);
        AdminState state = AdminState.capture(player);
        player.getInventory().clear();
        player.setGameMode(GameMode.CREATIVE);
        player.teleport(entryLocation(state.location(), replayWorld));

        ReplaySession session = new ReplaySession(plugin, config, npcFactory, player, dimension, replayWorld, state, time, records, skins, focusPlayer);
        sessions.put(player.getUniqueId(), session);
        session.start();

        String focusSuffix = focusPlayer == null || focusPlayer.isBlank() ? "" : Messages.raw(player, Key.FOCUS_SUFFIX, focusPlayer);
        Messages.send(config, player, Key.ENTERED_WORLD, time.format(TimeFormats.COMMAND_TIME), session.recordedPlayerCount(), focusSuffix);
    }

    private Map<UUID, List<SkinTextures>> prefetchSkins(List<ReplayRecord> records) {
        List<UUID> playerIds = records.stream()
                .filter(record -> record.type() == RecordType.PLAYER_FRAME)
                .map(record -> record.data().get("uuid"))
                .distinct()
                .map(this::parseUuid)
                .flatMap(Optional::stream)
                .collect(Collectors.toList());
        skinService.prefetch(playerIds);
        return playerIds.stream().collect(Collectors.toMap(uuid -> uuid, skinService::textures, (first, second) -> first));
    }

    private Optional<UUID> parseUuid(String raw) {
        try {
            return raw == null || raw.isBlank() ? Optional.empty() : Optional.of(UUID.fromString(raw));
        } catch (IllegalArgumentException ignored) {
            return Optional.empty();
        }
    }

    private void configureReplayWorld(World world) {
        world.setAutoSave(false);
        world.setGameRule(GameRule.DO_DAYLIGHT_CYCLE, false);
        world.setGameRule(GameRule.DO_MOB_SPAWNING, false);
        world.setGameRule(GameRule.DO_WEATHER_CYCLE, false);
        world.setGameRule(GameRule.KEEP_INVENTORY, true);
        world.setTime(6000L);
        world.setStorm(false);
        world.setThundering(false);
    }

    private static Location entryLocation(Location sourceLocation, World replayWorld) {
        double y = Math.max(
                replayWorld.getMinHeight() + 1.0D,
                Math.min(sourceLocation.getY(), replayWorld.getMaxHeight() - 1.0D)
        );
        return new Location(
                replayWorld,
                sourceLocation.getX(),
                y,
                sourceLocation.getZ(),
                sourceLocation.getYaw(),
                sourceLocation.getPitch()
        );
    }
}

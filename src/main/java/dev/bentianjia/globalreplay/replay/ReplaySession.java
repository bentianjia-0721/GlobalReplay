package dev.bentianjia.globalreplay.replay;

import dev.bentianjia.globalreplay.config.ReplayConfig;
import dev.bentianjia.globalreplay.i18n.Messages;
import dev.bentianjia.globalreplay.i18n.Messages.Key;
import dev.bentianjia.globalreplay.storage.RecordType;
import dev.bentianjia.globalreplay.storage.ReplayRecord;
import dev.bentianjia.globalreplay.util.TimeFormats;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public final class ReplaySession {
    private final JavaPlugin plugin;
    private final ReplayConfig config;
    private final ReplayNpcFactory npcFactory;
    private final UUID viewerId;
    private final String dimension;
    private final World replayWorld;
    private final AdminState adminState;
    private final LocalDateTime startTime;
    private final List<ReplayRecord> records;
    private final Map<UUID, List<SkinTextures>> skins;
    private final Map<UUID, ReplayNpc> npcs = new HashMap<>();
    private final String initialFocusPlayer;

    private BukkitTask task;
    private long timelineMillis;
    private long lastRealMillis;
    private int cursor;
    private double speed = 1.0D;
    private boolean paused;
    private boolean initialFocusResolved;
    private Long offlineSinceMillis;

    public ReplaySession(
            JavaPlugin plugin,
            ReplayConfig config,
            ReplayNpcFactory npcFactory,
            Player viewer,
            String dimension,
            World replayWorld,
            AdminState adminState,
            LocalDateTime startTime,
            List<ReplayRecord> records,
            Map<UUID, List<SkinTextures>> skins,
            String initialFocusPlayer
    ) {
        this.plugin = plugin;
        this.config = config;
        this.npcFactory = npcFactory;
        this.viewerId = viewer.getUniqueId();
        this.dimension = dimension;
        this.replayWorld = replayWorld;
        this.adminState = adminState;
        this.startTime = startTime;
        this.timelineMillis = TimeFormats.toEpochMillis(startTime);
        this.records = records.stream()
                .sorted(Comparator.comparingLong(ReplayRecord::timestamp))
                .toList();
        this.skins = Map.copyOf(skins);
        this.initialFocusPlayer = initialFocusPlayer == null || initialFocusPlayer.isBlank() ? null : initialFocusPlayer;
        this.cursor = firstRecordAtOrAfter(this.timelineMillis);
    }

    public void start() {
        stopTaskOnly();
        this.lastRealMillis = System.currentTimeMillis();
        this.task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1L, 1L);
    }

    public void stop(boolean restoreViewer) {
        stopTaskOnly();
        npcs.values().forEach(ReplayNpc::remove);
        npcs.clear();

        Player viewer = Bukkit.getPlayer(viewerId);
        if (restoreViewer && viewer != null) {
            adminState.restore(viewer);
        }
    }

    public World replayWorld() {
        return replayWorld;
    }

    public String dimension() {
        return dimension;
    }

    public LocalDateTime startTime() {
        return startTime;
    }

    public int recordedPlayerCount() {
        return (int) records.stream()
                .filter(record -> record.type() == RecordType.PLAYER_FRAME)
                .map(record -> record.data().get("uuid"))
                .filter(uuid -> uuid != null && !uuid.isBlank())
                .distinct()
                .count();
    }

    public void togglePause(Player player) {
        paused = !paused;
        lastRealMillis = System.currentTimeMillis();
        Messages.send(config, player, paused ? Key.REPLAY_PAUSED : Key.REPLAY_RESUMED);
    }

    public void setSpeed(Player player, double speed) {
        this.speed = speed;
        this.lastRealMillis = System.currentTimeMillis();
        Messages.send(config, player, Key.SPEED_SET, speed);
    }

    public void gotoTime(Player player, LocalDateTime time) {
        this.timelineMillis = TimeFormats.toEpochMillis(time);
        this.cursor = firstRecordAtOrAfter(this.timelineMillis);
        this.lastRealMillis = System.currentTimeMillis();
        this.offlineSinceMillis = null;
        npcs.values().forEach(ReplayNpc::remove);
        npcs.clear();
        Messages.send(config, player, Key.JUMPED, time.format(TimeFormats.COMMAND_TIME));
    }

    public boolean focus(Player player, String playerName) {
        Optional<ReplayNpc> npc = findNpc(player, playerName);
        if (npc.isEmpty()) {
            return false;
        }

        teleportNear(player, npc.get().location());
        return true;
    }

    private void tick() {
        Player viewer = Bukkit.getPlayer(viewerId);
        if (viewer == null) {
            stop(false);
            return;
        }

        if (!paused) {
            long now = System.currentTimeMillis();
            long elapsed = now - lastRealMillis;
            lastRealMillis = now;
            timelineMillis += (long) (elapsed * speed);
        } else {
            lastRealMillis = System.currentTimeMillis();
        }

        while (cursor < records.size() && records.get(cursor).timestamp() <= timelineMillis) {
            apply(records.get(cursor), viewer);
            cursor++;
        }
    }

    private void apply(ReplayRecord record, Player viewer) {
        switch (record.type()) {
            case PLAYER_FRAME -> applyPlayerFrame(record, viewer);
            case BLOCK_BREAK, EXPLOSION_BLOCK -> setBlock(record, Material.AIR);
            case BLOCK_PLACE -> setBlock(record, material(record.data().get("material")).orElse(Material.AIR));
            case PLAYER_LEFT_CLICK -> applyHandAnimation(record, false);
            case PLAYER_RIGHT_CLICK -> applyHandAnimation(record, offHand(record));
            case PLAYER_CONSUME -> applyConsume(record);
            case PLAYER_PICKUP_ITEM -> applyPickup(record);
            case PLAYER_DROP_ITEM -> applyDrop(record);
            case PLAYER_HELD_ITEM -> applyHeldItem(record);
            case PLAYER_INVENTORY_CLICK -> applyInventoryClick(record);
            case CONTAINER_OPEN -> applyContainerInteraction(record, true);
            case CONTAINER_CLOSE -> applyContainerInteraction(record, false);
            case PLAYER_DEATH -> viewer.sendMessage(config.message("&7" + record.data().getOrDefault("message", Messages.raw(viewer, Key.PLAYER_DIED))));
            case SERVER_STOP -> offlineSinceMillis = record.timestamp();
            case SERVER_START -> applyServerStart(record, viewer);
            default -> {
            }
        }
    }

    private void applyPlayerFrame(ReplayRecord record, Player viewer) {
        Map<String, String> data = record.data();
        UUID playerId;
        try {
            playerId = UUID.fromString(data.getOrDefault("uuid", ""));
        } catch (IllegalArgumentException exception) {
            return;
        }

        Location location = new Location(
                replayWorld,
                number(data.get("x")),
                number(data.get("y")),
                number(data.get("z")),
                (float) number(data.get("yaw")),
                (float) number(data.get("pitch"))
        );
        String name = data.getOrDefault("name", playerId.toString());
        String displayName = data.getOrDefault("displayName", name);

        npcs.compute(playerId, (ignored, existing) -> {
            if (existing == null) {
                return npcFactory.spawn(viewer, playerId, name, displayName, skins.getOrDefault(playerId, List.of()), location);
            }
            existing.update(displayName, location);
            return existing;
        });

        if (!initialFocusResolved && initialFocusPlayer != null && matchesInitialTarget(viewer, playerId, name, displayName)) {
            teleportNear(viewer, location);
            initialFocusResolved = true;
            Messages.send(config, viewer, Key.FOCUSED_PLAYER, name);
        }
    }

    private void setBlock(ReplayRecord record, Material material) {
        int x = integer(record.data().get("x"));
        int y = integer(record.data().get("y"));
        int z = integer(record.data().get("z"));
        if (y < replayWorld.getMinHeight() || y > replayWorld.getMaxHeight()) {
            return;
        }
        Block block = replayWorld.getBlockAt(x, y, z);
        block.setType(material, false);
    }

    private void applyHandAnimation(ReplayRecord record, boolean offHand) {
        npc(record).ifPresent(replayNpc -> replayNpc.swingHand(offHand));
    }

    private void applyConsume(ReplayRecord record) {
        npc(record).ifPresent(replayNpc -> replayNpc.consume(record.data().getOrDefault("item", "AIR"), offHand(record)));
    }

    private void applyPickup(ReplayRecord record) {
        npc(record).ifPresent(replayNpc -> replayNpc.pickupItem(item(record), amount(record)));
    }

    private void applyDrop(ReplayRecord record) {
        npc(record).ifPresent(replayNpc -> replayNpc.dropItem(item(record), amount(record)));
    }

    private void applyHeldItem(ReplayRecord record) {
        npc(record).ifPresent(replayNpc -> replayNpc.setHeldItem(item(record), false));
    }

    private void applyInventoryClick(ReplayRecord record) {
        npc(record).ifPresent(replayNpc -> {
            replayNpc.swingHand(false);
            String item = item(record);
            if (!Material.AIR.name().equalsIgnoreCase(item)) {
                replayNpc.setHeldItem(item, false);
            }
        });
    }

    private void applyContainerInteraction(ReplayRecord record, boolean open) {
        Location blockLocation = new Location(
                replayWorld,
                integer(record.data().get("x")),
                integer(record.data().get("y")),
                integer(record.data().get("z"))
        );
        npc(record).ifPresent(replayNpc -> replayNpc.interactContainer(
                open,
                blockLocation,
                record.data().getOrDefault("material", Material.CHEST.name())
        ));
    }

    private Optional<ReplayNpc> npc(ReplayRecord record) {
        try {
            return Optional.ofNullable(npcs.get(UUID.fromString(record.data().getOrDefault("uuid", ""))));
        } catch (IllegalArgumentException exception) {
            return Optional.empty();
        }
    }

    private Optional<ReplayNpc> findNpc(Player viewer, String target) {
        Optional<UUID> targetId = targetUuid(viewer, target);
        if (targetId.isPresent()) {
            return Optional.ofNullable(npcs.get(targetId.get()));
        }

        String normalized = plainText(target);
        if (normalized.equalsIgnoreCase(viewer.getName())) {
            ReplayNpc selfNpc = npcs.get(viewer.getUniqueId());
            if (selfNpc != null) {
                return Optional.of(selfNpc);
            }
        }

        return npcs.values().stream()
                .filter(candidate -> plainText(candidate.playerName()).equalsIgnoreCase(normalized))
                .findFirst();
    }

    private boolean matchesInitialTarget(Player viewer, UUID playerId, String name, String displayName) {
        Optional<UUID> targetId = targetUuid(viewer, initialFocusPlayer);
        if (targetId.isPresent()) {
            return playerId.equals(targetId.get());
        }

        String normalized = plainText(initialFocusPlayer);
        if (normalized.equalsIgnoreCase(viewer.getName())) {
            return playerId.equals(viewer.getUniqueId());
        }
        return plainText(name).equalsIgnoreCase(normalized) || plainText(displayName).equalsIgnoreCase(normalized);
    }

    private static Optional<UUID> targetUuid(Player viewer, String target) {
        String normalized = plainText(target);
        if (normalized.equalsIgnoreCase("me") || normalized.equalsIgnoreCase("self") || normalized.equalsIgnoreCase("@s")) {
            return Optional.of(viewer.getUniqueId());
        }
        try {
            return Optional.of(UUID.fromString(normalized));
        } catch (IllegalArgumentException exception) {
            return Optional.empty();
        }
    }

    private static boolean offHand(ReplayRecord record) {
        return "OFF".equalsIgnoreCase(record.data().getOrDefault("hand", "MAIN"));
    }

    private static String item(ReplayRecord record) {
        return record.data().getOrDefault("item", Material.AIR.name());
    }

    private static int amount(ReplayRecord record) {
        return Math.max(1, integer(record.data().get("amount")));
    }

    private void applyServerStart(ReplayRecord record, Player viewer) {
        if (offlineSinceMillis == null) {
            return;
        }

        long minutes = Math.max(1L, (record.timestamp() - offlineSinceMillis) / 60_000L);
        Messages.send(config, viewer, Key.SERVER_OFFLINE, minutes);
        offlineSinceMillis = null;
    }

    private int firstRecordAtOrAfter(long timestamp) {
        for (int index = 0; index < records.size(); index++) {
            if (records.get(index).timestamp() >= timestamp) {
                return index;
            }
        }
        return records.size();
    }

    private void stopTaskOnly() {
        if (task != null) {
            task.cancel();
            task = null;
        }
    }

    private static void teleportNear(Player player, Location location) {
        player.teleport(location.clone().add(1.5D, 1.0D, 1.5D));
    }

    private static Optional<Material> material(String raw) {
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }
        try {
            return Optional.of(Material.valueOf(raw.toUpperCase(Locale.ROOT)));
        } catch (IllegalArgumentException ignored) {
            return Optional.empty();
        }
    }

    private static double number(String raw) {
        if (raw == null) {
            return 0.0D;
        }
        try {
            return Double.parseDouble(raw);
        } catch (NumberFormatException ignored) {
            return 0.0D;
        }
    }

    private static int integer(String raw) {
        if (raw == null) {
            return 0;
        }
        try {
            return Integer.parseInt(raw);
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }

    private static String plainText(String raw) {
        if (raw == null) {
            return "";
        }
        return raw.trim()
                .replaceAll("(?i)§[0-9A-FK-OR]", "")
                .replaceAll("(?i)&[0-9A-FK-OR]", "");
    }
}

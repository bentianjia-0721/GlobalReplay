package dev.bentianjia.globalreplay.recording;

import dev.bentianjia.globalreplay.exclusion.ExclusionService;
import dev.bentianjia.globalreplay.storage.RecordType;
import dev.bentianjia.globalreplay.storage.ReplayRecord;
import dev.bentianjia.globalreplay.storage.ReplayStorage;
import dev.bentianjia.globalreplay.util.WorldKeys;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.EntitySpawnEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerAnimationEvent;
import org.bukkit.event.player.PlayerAnimationType;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.BlockInventoryHolder;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.io.IOException;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

public final class RecordingService implements Listener {
    private static final long IDLE_SAMPLE_MILLIS = 10_000L;
    private static final long MOVING_SAMPLE_MILLIS = 1_000L;
    private static final long COMBAT_SAMPLE_MILLIS = 50L;
    private static final long COMBAT_WINDOW_MILLIS = 5_000L;

    private final JavaPlugin plugin;
    private final ReplayStorage storage;
    private final ExclusionService exclusionService;
    private final Map<UUID, SampleState> samples = new ConcurrentHashMap<>();
    private BukkitTask samplerTask;

    public RecordingService(JavaPlugin plugin, ReplayStorage storage, ExclusionService exclusionService) {
        this.plugin = plugin;
        this.storage = storage;
        this.exclusionService = exclusionService;
    }

    public void start() {
        stopSamplerOnly();
        recordServerMarker(RecordType.SERVER_START);
        samplerTask = plugin.getServer().getScheduler().runTaskTimer(plugin, this::samplePlayers, 1L, 1L);
    }

    public void stop() {
        stopSamplerOnly();
        recordServerMarker(RecordType.SERVER_STOP);
    }

    private void stopSamplerOnly() {
        if (samplerTask != null) {
            samplerTask.cancel();
            samplerTask = null;
        }
    }

    private void samplePlayers() {
        long now = System.currentTimeMillis();
        for (var player : plugin.getServer().getOnlinePlayers()) {
            if (exclusionService.isExcluded(player)) {
                samples.remove(player.getUniqueId());
                continue;
            }

            SampleState state = samples.computeIfAbsent(player.getUniqueId(), ignored -> new SampleState());
            boolean moving = state.lastLocation == null || movedMeaningfully(state.lastLocation, player.getLocation());
            boolean combat = state.combatUntilMillis >= now;
            long interval = combat ? COMBAT_SAMPLE_MILLIS : moving ? MOVING_SAMPLE_MILLIS : IDLE_SAMPLE_MILLIS;

            if (now - state.lastFrameMillis >= interval) {
                recordPlayerFrame(player.getUniqueId(), player.getName(), player.getDisplayName(), player.getLocation(), player.getGameMode(), combat);
                state.lastFrameMillis = now;
                state.lastLocation = player.getLocation().clone();
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onJoin(PlayerJoinEvent event) {
        if (exclusionService.isExcluded(event.getPlayer())) {
            return;
        }

        Location location = event.getPlayer().getLocation();
        storage.enqueue(ReplayRecord.of(WorldKeys.fromWorld(location.getWorld()), RecordType.PLAYER_JOIN, data(
                "uuid", event.getPlayer().getUniqueId().toString(),
                "name", event.getPlayer().getName(),
                "displayName", event.getPlayer().getDisplayName(),
                "x", number(location.getX()),
                "y", number(location.getY()),
                "z", number(location.getZ())
        )));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        samples.remove(event.getPlayer().getUniqueId());
        if (exclusionService.isExcluded(event.getPlayer())) {
            return;
        }

        Location location = event.getPlayer().getLocation();
        storage.enqueue(ReplayRecord.of(WorldKeys.fromWorld(location.getWorld()), RecordType.PLAYER_QUIT, data(
                "uuid", event.getPlayer().getUniqueId().toString(),
                "name", event.getPlayer().getName(),
                "displayName", event.getPlayer().getDisplayName(),
                "x", number(location.getX()),
                "y", number(location.getY()),
                "z", number(location.getZ())
        )));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        if (exclusionService.isExcluded(event.getPlayer())) {
            return;
        }

        Block block = event.getBlock();
        storage.enqueue(ReplayRecord.of(WorldKeys.fromWorld(block.getWorld()), RecordType.BLOCK_BREAK, blockData(block,
                "player", event.getPlayer().getUniqueId().toString(),
                "material", block.getType().name()
        )));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        if (exclusionService.isExcluded(event.getPlayer())) {
            return;
        }

        Block block = event.getBlockPlaced();
        storage.enqueue(ReplayRecord.of(WorldKeys.fromWorld(block.getWorld()), RecordType.BLOCK_PLACE, blockData(block,
                "player", event.getPlayer().getUniqueId().toString(),
                "material", block.getType().name()
        )));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onExplosion(EntityExplodeEvent event) {
        for (Block block : event.blockList()) {
            storage.enqueue(ReplayRecord.of(WorldKeys.fromWorld(block.getWorld()), RecordType.EXPLOSION_BLOCK, blockData(block,
                    "entity", event.getEntity() == null ? "unknown" : event.getEntityType().name(),
                    "material", block.getType().name()
            )));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onInventoryClick(InventoryClickEvent event) {
        scheduleInventorySnapshot(event.getInventory());
        if (event.getWhoClicked() instanceof org.bukkit.entity.Player player) {
            recordInventoryClick(player, event.getAction().name(), event.getClick().name(), event.getSlot(), event.getCurrentItem(), event.getCursor());
            schedulePlayerInventorySnapshot(player.getUniqueId());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onInventoryDrag(InventoryDragEvent event) {
        scheduleInventorySnapshot(event.getInventory());
        if (event.getWhoClicked() instanceof org.bukkit.entity.Player player) {
            recordInventoryClick(player, "DRAG", "DRAG", -1, event.getOldCursor(), null);
            schedulePlayerInventorySnapshot(player.getUniqueId());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onInventoryOpen(InventoryOpenEvent event) {
        if (event.getPlayer() instanceof org.bukkit.entity.Player player) {
            recordContainerAccess(event.getInventory(), player, RecordType.CONTAINER_OPEN);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onInventoryClose(InventoryCloseEvent event) {
        scheduleInventorySnapshot(event.getInventory());
        if (event.getPlayer() instanceof org.bukkit.entity.Player player) {
            recordContainerAccess(event.getInventory(), player, RecordType.CONTAINER_CLOSE);
            schedulePlayerInventorySnapshot(player.getUniqueId());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof org.bukkit.entity.Player player && !exclusionService.isExcluded(player)) {
            markCombat(player.getUniqueId());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamageByEntity(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof org.bukkit.entity.Player player && !exclusionService.isExcluded(player)) {
            markCombat(player.getUniqueId());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerAnimation(PlayerAnimationEvent event) {
        if (event.getAnimationType() != PlayerAnimationType.ARM_SWING || exclusionService.isExcluded(event.getPlayer())) {
            return;
        }

        Location location = event.getPlayer().getLocation();
        storage.enqueue(ReplayRecord.of(WorldKeys.fromWorld(location.getWorld()), RecordType.PLAYER_LEFT_CLICK, data(
                "uuid", event.getPlayer().getUniqueId().toString(),
                "name", event.getPlayer().getName(),
                "hand", "MAIN",
                "item", itemType(event.getPlayer().getInventory().getItemInMainHand())
        )));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onInteract(PlayerInteractEvent event) {
        if (exclusionService.isExcluded(event.getPlayer())) {
            return;
        }

        switch (event.getAction()) {
            case RIGHT_CLICK_AIR, RIGHT_CLICK_BLOCK -> {
                Location location = event.getPlayer().getLocation();
                EquipmentSlot hand = event.getHand() == null ? EquipmentSlot.HAND : event.getHand();
                storage.enqueue(ReplayRecord.of(WorldKeys.fromWorld(location.getWorld()), RecordType.PLAYER_RIGHT_CLICK, data(
                        "uuid", event.getPlayer().getUniqueId().toString(),
                        "name", event.getPlayer().getName(),
                        "hand", hand == EquipmentSlot.OFF_HAND ? "OFF" : "MAIN",
                        "item", itemType(event.getItem()),
                        "target", event.getClickedBlock() == null ? "AIR" : event.getClickedBlock().getType().name()
                )));
            }
            default -> {
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onConsume(PlayerItemConsumeEvent event) {
        if (exclusionService.isExcluded(event.getPlayer())) {
            return;
        }

        Location location = event.getPlayer().getLocation();
        EquipmentSlot hand = event.getHand() == null ? EquipmentSlot.HAND : event.getHand();
        storage.enqueue(ReplayRecord.of(WorldKeys.fromWorld(location.getWorld()), RecordType.PLAYER_CONSUME, data(
                "uuid", event.getPlayer().getUniqueId().toString(),
                "name", event.getPlayer().getName(),
                "hand", hand == EquipmentSlot.OFF_HAND ? "OFF" : "MAIN",
                "item", itemType(event.getItem())
        )));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPickupItem(EntityPickupItemEvent event) {
        if (!(event.getEntity() instanceof org.bukkit.entity.Player player) || exclusionService.isExcluded(player)) {
            return;
        }

        Location location = player.getLocation();
        ItemStack item = event.getItem().getItemStack();
        storage.enqueue(ReplayRecord.of(WorldKeys.fromWorld(location.getWorld()), RecordType.PLAYER_PICKUP_ITEM, data(
                "uuid", player.getUniqueId().toString(),
                "name", player.getName(),
                "displayName", player.getDisplayName(),
                "item", itemType(item),
                "amount", Integer.toString(item == null ? 0 : item.getAmount())
        )));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDropItem(PlayerDropItemEvent event) {
        if (exclusionService.isExcluded(event.getPlayer())) {
            return;
        }

        Location location = event.getPlayer().getLocation();
        ItemStack item = event.getItemDrop().getItemStack();
        storage.enqueue(ReplayRecord.of(WorldKeys.fromWorld(location.getWorld()), RecordType.PLAYER_DROP_ITEM, data(
                "uuid", event.getPlayer().getUniqueId().toString(),
                "name", event.getPlayer().getName(),
                "displayName", event.getPlayer().getDisplayName(),
                "item", itemType(item),
                "amount", Integer.toString(item == null ? 0 : item.getAmount())
        )));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHeldItem(PlayerItemHeldEvent event) {
        if (exclusionService.isExcluded(event.getPlayer())) {
            return;
        }

        UUID playerId = event.getPlayer().getUniqueId();
        int previousSlot = event.getPreviousSlot();
        int newSlot = event.getNewSlot();
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            org.bukkit.entity.Player player = plugin.getServer().getPlayer(playerId);
            if (player == null || exclusionService.isExcluded(player)) {
                return;
            }

            Location location = player.getLocation();
            ItemStack item = player.getInventory().getItem(newSlot);
            storage.enqueue(ReplayRecord.of(WorldKeys.fromWorld(location.getWorld()), RecordType.PLAYER_HELD_ITEM, data(
                    "uuid", playerId.toString(),
                    "name", player.getName(),
                    "displayName", player.getDisplayName(),
                    "previousSlot", Integer.toString(previousSlot),
                    "newSlot", Integer.toString(newSlot),
                    "item", itemType(item)
            )));
        });
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent event) {
        if (exclusionService.isExcluded(event.getEntity())) {
            return;
        }

        Location location = event.getEntity().getLocation();
        storage.enqueue(ReplayRecord.of(WorldKeys.fromWorld(location.getWorld()), RecordType.PLAYER_DEATH, data(
                "uuid", event.getEntity().getUniqueId().toString(),
                "name", event.getEntity().getName(),
                "displayName", event.getEntity().getDisplayName(),
                "message", event.getDeathMessage() == null ? "" : event.getDeathMessage(),
                "x", number(location.getX()),
                "y", number(location.getY()),
                "z", number(location.getZ())
        )));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRespawn(PlayerRespawnEvent event) {
        if (exclusionService.isExcluded(event.getPlayer())) {
            return;
        }

        Location location = event.getRespawnLocation();
        storage.enqueue(ReplayRecord.of(WorldKeys.fromWorld(location.getWorld()), RecordType.PLAYER_RESPAWN, data(
                "uuid", event.getPlayer().getUniqueId().toString(),
                "name", event.getPlayer().getName(),
                "displayName", event.getPlayer().getDisplayName(),
                "x", number(location.getX()),
                "y", number(location.getY()),
                "z", number(location.getZ())
        )));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        if (event.getFrom().getWorld() == null || event.getTo() == null || event.getTo().getWorld() == null) {
            return;
        }
        if (event.getFrom().getWorld().equals(event.getTo().getWorld()) || exclusionService.isExcluded(event.getPlayer())) {
            return;
        }

        storage.enqueue(ReplayRecord.of(WorldKeys.fromWorld(event.getFrom().getWorld()), RecordType.DIMENSION_CHANGE, data(
                "uuid", event.getPlayer().getUniqueId().toString(),
                "name", event.getPlayer().getName(),
                "fromWorld", WorldKeys.fromWorld(event.getFrom().getWorld()),
                "toWorld", WorldKeys.fromWorld(event.getTo().getWorld()),
                "fromX", number(event.getFrom().getX()),
                "fromY", number(event.getFrom().getY()),
                "fromZ", number(event.getFrom().getZ()),
                "toX", number(event.getTo().getX()),
                "toY", number(event.getTo().getY()),
                "toZ", number(event.getTo().getZ())
        )));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onChangedWorld(PlayerChangedWorldEvent event) {
        if (exclusionService.isExcluded(event.getPlayer())) {
            return;
        }
        Location location = event.getPlayer().getLocation();
        storage.enqueue(ReplayRecord.of(WorldKeys.fromWorld(location.getWorld()), RecordType.DIMENSION_CHANGE, data(
                "uuid", event.getPlayer().getUniqueId().toString(),
                "name", event.getPlayer().getName(),
                "fromWorld", WorldKeys.fromWorld(event.getFrom()),
                "toWorld", WorldKeys.fromWorld(location.getWorld()),
                "toX", number(location.getX()),
                "toY", number(location.getY()),
                "toZ", number(location.getZ())
        )));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntitySpawn(EntitySpawnEvent event) {
        exclusionService.isExcluded(event.getEntity());
    }

    private void recordPlayerFrame(UUID uuid, String name, String displayName, Location location, GameMode gameMode, boolean combat) {
        storage.enqueue(ReplayRecord.of(WorldKeys.fromWorld(location.getWorld()), RecordType.PLAYER_FRAME, data(
                "uuid", uuid.toString(),
                "name", name,
                "displayName", displayName,
                "x", number(location.getX()),
                "y", number(location.getY()),
                "z", number(location.getZ()),
                "yaw", number(location.getYaw()),
                "pitch", number(location.getPitch()),
                "gameMode", gameMode.name(),
                "combat", Boolean.toString(combat)
        )));
    }

    private void scheduleInventorySnapshot(Inventory inventory) {
        if (!(inventory.getHolder() instanceof BlockInventoryHolder holder)) {
            return;
        }

        plugin.getServer().getScheduler().runTask(plugin, () -> {
            Block block = holder.getBlock();
            try {
                storage.enqueue(ReplayRecord.of(WorldKeys.fromWorld(block.getWorld()), RecordType.CONTAINER_SNAPSHOT, blockData(block,
                        "snapshot", ItemSnapshotCodec.encode(inventory.getContents())
                )));
            } catch (IOException exception) {
                plugin.getLogger().log(Level.WARNING, "Failed to encode container snapshot", exception);
            }
        });
    }

    private void schedulePlayerInventorySnapshot(UUID playerId) {
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            org.bukkit.entity.Player player = plugin.getServer().getPlayer(playerId);
            if (player == null || exclusionService.isExcluded(player)) {
                return;
            }

            PlayerInventory inventory = player.getInventory();
            try {
                storage.enqueue(ReplayRecord.of(WorldKeys.fromWorld(player.getWorld()), RecordType.PLAYER_INVENTORY, data(
                        "uuid", playerId.toString(),
                        "name", player.getName(),
                        "storage", ItemSnapshotCodec.encode(inventory.getStorageContents()),
                        "armor", ItemSnapshotCodec.encode(inventory.getArmorContents()),
                        "extra", ItemSnapshotCodec.encode(inventory.getExtraContents())
                )));
            } catch (IOException exception) {
                plugin.getLogger().log(Level.WARNING, "Failed to encode player inventory snapshot", exception);
            }
        });
    }

    private void recordInventoryClick(org.bukkit.entity.Player player, String action, String click, int slot, ItemStack currentItem, ItemStack cursorItem) {
        if (exclusionService.isExcluded(player)) {
            return;
        }

        Location location = player.getLocation();
        storage.enqueue(ReplayRecord.of(WorldKeys.fromWorld(location.getWorld()), RecordType.PLAYER_INVENTORY_CLICK, data(
                "uuid", player.getUniqueId().toString(),
                "name", player.getName(),
                "displayName", player.getDisplayName(),
                "action", action,
                "click", click,
                "slot", Integer.toString(slot),
                "item", firstItemType(currentItem, cursorItem)
        )));
    }

    private void recordContainerAccess(Inventory inventory, org.bukkit.entity.Player player, RecordType type) {
        if (exclusionService.isExcluded(player) || !(inventory.getHolder() instanceof BlockInventoryHolder holder)) {
            return;
        }

        Block block = holder.getBlock();
        storage.enqueue(ReplayRecord.of(WorldKeys.fromWorld(block.getWorld()), type, blockData(block,
                "uuid", player.getUniqueId().toString(),
                "name", player.getName(),
                "displayName", player.getDisplayName(),
                "container", inventory.getType().name(),
                "material", block.getType().name()
        )));
    }

    private void markCombat(UUID uuid) {
        samples.computeIfAbsent(uuid, ignored -> new SampleState()).combatUntilMillis = System.currentTimeMillis() + COMBAT_WINDOW_MILLIS;
    }

    private void recordServerMarker(RecordType type) {
        storage.enqueue(ReplayRecord.of("_server", type, data(
                "server", plugin.getServer().getName(),
                "onlinePlayers", Integer.toString(plugin.getServer().getOnlinePlayers().size())
        )));
    }

    private static boolean movedMeaningfully(Location previous, Location current) {
        if (previous.getWorld() == null || current.getWorld() == null || !previous.getWorld().equals(current.getWorld())) {
            return true;
        }
        return previous.distanceSquared(current) > 0.0001D
                || Math.abs(previous.getYaw() - current.getYaw()) > 1.0F
                || Math.abs(previous.getPitch() - current.getPitch()) > 1.0F;
    }

    private static Map<String, String> blockData(Block block, String... pairs) {
        Map<String, String> data = data(
                "x", Integer.toString(block.getX()),
                "y", Integer.toString(block.getY()),
                "z", Integer.toString(block.getZ())
        );
        for (int index = 0; index + 1 < pairs.length; index += 2) {
            data.put(pairs[index], pairs[index + 1]);
        }
        return data;
    }

    private static Map<String, String> data(String... pairs) {
        Map<String, String> data = new HashMap<>();
        for (int index = 0; index + 1 < pairs.length; index += 2) {
            data.put(pairs[index], pairs[index + 1]);
        }
        return data;
    }

    private static String number(double number) {
        return String.format(Locale.ROOT, "%.4f", number);
    }

    private static String itemType(ItemStack item) {
        return item == null ? Material.AIR.name() : item.getType().name();
    }

    private static String firstItemType(ItemStack first, ItemStack second) {
        String firstType = itemType(first);
        return Material.AIR.name().equals(firstType) ? itemType(second) : firstType;
    }

    private static final class SampleState {
        private Location lastLocation;
        private long lastFrameMillis;
        private long combatUntilMillis;
    }
}

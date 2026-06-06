package dev.bentianjia.globalreplay.replay;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.protocol.entity.data.EntityData;
import com.github.retrooper.packetevents.protocol.entity.data.EntityDataTypes;
import com.github.retrooper.packetevents.protocol.item.ItemStack;
import com.github.retrooper.packetevents.protocol.player.Equipment;
import com.github.retrooper.packetevents.protocol.player.EquipmentSlot;
import com.github.retrooper.packetevents.protocol.player.GameMode;
import com.github.retrooper.packetevents.protocol.player.TextureProperty;
import com.github.retrooper.packetevents.protocol.player.UserProfile;
import com.github.retrooper.packetevents.protocol.world.Location;
import com.github.retrooper.packetevents.protocol.world.states.WrappedBlockState;
import com.github.retrooper.packetevents.util.Vector3i;
import com.github.retrooper.packetevents.wrapper.PacketWrapper;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerBlockAction;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerCollectItem;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerDestroyEntities;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityAnimation;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityAnimation.EntityAnimationType;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityEquipment;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityHeadLook;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityMetadata;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityTeleport;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerPlayerInfoRemove;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerPlayerInfoUpdate;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSpawnPlayer;
import dev.bentianjia.globalreplay.exclusion.ExclusionService;
import io.github.retrooper.packetevents.util.SpigotConversionUtil;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;

import java.nio.charset.StandardCharsets;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

public final class PacketEventsReplayNpc implements ReplayNpc {
    private static final AtomicInteger ENTITY_IDS = new AtomicInteger(1_500_000);

    private final JavaPlugin plugin;
    private final UUID viewerId;
    private final UUID playerId;
    private final UUID clientProfileId;
    private final String playerName;
    private final int entityId;
    private org.bukkit.Location lastLocation;

    private PacketEventsReplayNpc(JavaPlugin plugin, Player viewer, UUID playerId, String playerName, int entityId, org.bukkit.Location location) {
        this.plugin = plugin;
        this.viewerId = viewer.getUniqueId();
        this.playerId = playerId;
        this.clientProfileId = UUID.nameUUIDFromBytes(("globalreplay:" + viewer.getUniqueId() + ":" + playerId + ":" + entityId).getBytes(StandardCharsets.UTF_8));
        this.playerName = playerName;
        this.entityId = entityId;
        this.lastLocation = location.clone();
    }

    public static PacketEventsReplayNpc spawn(JavaPlugin plugin, Player viewer, UUID playerId, String playerName, String displayName, List<SkinTextures> textures, org.bukkit.Location location) {
        int entityId = ENTITY_IDS.incrementAndGet();
        PacketEventsReplayNpc npc = new PacketEventsReplayNpc(plugin, viewer, playerId, playerName, entityId, location);
        npc.spawnPackets(viewer, displayName, textures);
        return npc;
    }

    @Override
    public UUID playerId() {
        return playerId;
    }

    @Override
    public String playerName() {
        return playerName;
    }

    @Override
    public org.bukkit.Location location() {
        return lastLocation.clone();
    }

    @Override
    public void update(String displayName, org.bukkit.Location location) {
        this.lastLocation = location.clone();
        Player viewer = plugin.getServer().getPlayer(viewerId);
        if (viewer == null) {
            return;
        }

        send(viewer, new WrapperPlayServerEntityTeleport(entityId, toPacketLocation(location), true));
        send(viewer, new WrapperPlayServerEntityHeadLook(entityId, location.getYaw()));
    }

    @Override
    public void swingHand(boolean offHand) {
        Player viewer = plugin.getServer().getPlayer(viewerId);
        if (viewer == null) {
            return;
        }

        send(viewer, new WrapperPlayServerEntityAnimation(
                entityId,
                offHand ? EntityAnimationType.SWING_OFF_HAND : EntityAnimationType.SWING_MAIN_ARM
        ));
    }

    @Override
    public void setHeldItem(String itemType, boolean offHand) {
        Player viewer = plugin.getServer().getPlayer(viewerId);
        if (viewer == null) {
            return;
        }

        send(viewer, equipmentPacket(itemType, offHand));
    }

    @Override
    public void pickupItem(String itemType, int amount) {
        if (Material.AIR.name().equalsIgnoreCase(itemType)) {
            return;
        }

        swingHand(false);
        setHeldItem(itemType, false);
        spawnPickupAnimation(itemType, amount);
    }

    @Override
    public void dropItem(String itemType, int amount) {
        if (Material.AIR.name().equalsIgnoreCase(itemType)) {
            return;
        }

        swingHand(false);
        spawnDroppedItem(itemType, amount);
        setHeldItem(Material.AIR.name(), false);
    }

    @Override
    public void interactContainer(boolean open, org.bukkit.Location blockLocation, String material) {
        swingHand(false);
        Player viewer = plugin.getServer().getPlayer(viewerId);
        if (viewer == null || blockLocation == null) {
            return;
        }

        WrappedBlockState blockState = WrappedBlockState.getByString("minecraft:" + materialName(material).toLowerCase(Locale.ROOT));
        if (blockState == null) {
            return;
        }

        send(viewer, new WrapperPlayServerBlockAction(
                new Vector3i(blockLocation.getBlockX(), blockLocation.getBlockY(), blockLocation.getBlockZ()),
                1,
                open ? 1 : 0,
                blockState.getGlobalId()
        ));
    }

    @Override
    public void consume(String itemType, boolean offHand) {
        Player viewer = plugin.getServer().getPlayer(viewerId);
        if (viewer == null) {
            return;
        }

        swingHand(offHand);
        send(viewer, equipmentPacket(itemType, offHand));
        send(viewer, new WrapperPlayServerEntityMetadata(entityId, livingHandMetadata(offHand)));

        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            Player onlineViewer = plugin.getServer().getPlayer(viewerId);
            if (onlineViewer == null) {
                return;
            }
            send(onlineViewer, new WrapperPlayServerEntityMetadata(entityId, livingHandMetadata(false, (byte) 0)));
            send(onlineViewer, equipmentPacket(Material.AIR.name(), offHand));
        }, 32L);
    }

    @Override
    public void remove() {
        Player viewer = plugin.getServer().getPlayer(viewerId);
        if (viewer == null) {
            return;
        }

        send(viewer, new WrapperPlayServerDestroyEntities(entityId));
        send(viewer, new WrapperPlayServerPlayerInfoRemove(clientProfileId));
    }

    private void spawnPackets(Player viewer, String displayName, List<SkinTextures> textures) {
        UserProfile profile = new UserProfile(clientProfileId, safeProfileName(playerName), toTextureProperties(textures));
        Component display = LegacyComponentSerializer.legacySection().deserialize(displayName == null || displayName.isBlank() ? playerName : displayName);
        WrapperPlayServerPlayerInfoUpdate.PlayerInfo playerInfo = new WrapperPlayServerPlayerInfoUpdate.PlayerInfo(
                profile,
                true,
                0,
                GameMode.CREATIVE,
                display,
                null
        );

        send(viewer, new WrapperPlayServerPlayerInfoUpdate(
                EnumSet.of(
                        WrapperPlayServerPlayerInfoUpdate.Action.ADD_PLAYER,
                        WrapperPlayServerPlayerInfoUpdate.Action.UPDATE_LISTED,
                        WrapperPlayServerPlayerInfoUpdate.Action.UPDATE_DISPLAY_NAME
                ),
                List.of(playerInfo)
        ));
        send(viewer, new WrapperPlayServerSpawnPlayer(entityId, clientProfileId, toPacketLocation(lastLocation), playerMetadata()));
        send(viewer, new WrapperPlayServerEntityMetadata(entityId, playerMetadata()));
        send(viewer, new WrapperPlayServerEntityTeleport(entityId, toPacketLocation(lastLocation), true));
        send(viewer, new WrapperPlayServerEntityHeadLook(entityId, lastLocation.getYaw()));

        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            Player onlineViewer = plugin.getServer().getPlayer(viewerId);
            if (onlineViewer != null) {
                send(onlineViewer, new WrapperPlayServerPlayerInfoRemove(clientProfileId));
            }
        }, 60L);
    }

    private static List<EntityData<?>> playerMetadata() {
        return List.of(
                new EntityData<>(0, EntityDataTypes.BYTE, (byte) 0),
                new EntityData<>(17, EntityDataTypes.BYTE, (byte) 0x7F)
        );
    }

    private static List<EntityData<?>> livingHandMetadata(boolean offHand) {
        return livingHandMetadata(offHand, (byte) (offHand ? 0x03 : 0x01));
    }

    private static List<EntityData<?>> livingHandMetadata(boolean offHand, byte value) {
        return List.of(new EntityData<>(8, EntityDataTypes.BYTE, value));
    }

    private WrapperPlayServerEntityEquipment equipmentPacket(String itemType, boolean offHand) {
        return new WrapperPlayServerEntityEquipment(entityId, List.of(new Equipment(
                offHand ? EquipmentSlot.OFF_HAND : EquipmentSlot.MAIN_HAND,
                itemStack(itemType)
        )));
    }

    private void spawnPickupAnimation(String itemType, int amount) {
        if (lastLocation.getWorld() == null) {
            return;
        }

        org.bukkit.entity.Item item = lastLocation.getWorld().dropItem(
                lastLocation.clone().add(0.35D, 0.25D, 0.35D),
                bukkitItemStack(itemType, amount)
        );
        item.setPickupDelay(Integer.MAX_VALUE);
        item.setGravity(false);
        item.setVelocity(new Vector(0.0D, 0.0D, 0.0D));
        item.setMetadata(ExclusionService.REPLAY_NPC_METADATA, new FixedMetadataValue(plugin, true));

        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            Player viewer = plugin.getServer().getPlayer(viewerId);
            if (viewer != null && item.isValid()) {
                send(viewer, new WrapperPlayServerCollectItem(item.getEntityId(), entityId, Math.max(1, amount)));
            }
            item.remove();
        }, 2L);
    }

    private void spawnDroppedItem(String itemType, int amount) {
        if (lastLocation.getWorld() == null) {
            return;
        }

        org.bukkit.entity.Item item = lastLocation.getWorld().dropItem(
                lastLocation.clone().add(0.0D, 1.25D, 0.0D),
                bukkitItemStack(itemType, amount)
        );
        item.setPickupDelay(Integer.MAX_VALUE);
        item.setMetadata(ExclusionService.REPLAY_NPC_METADATA, new FixedMetadataValue(plugin, true));
        Vector direction = lastLocation.getDirection().multiply(0.22D);
        direction.setY(0.15D);
        item.setVelocity(direction);

        plugin.getServer().getScheduler().runTaskLater(plugin, item::remove, 80L);
    }

    private static List<TextureProperty> toTextureProperties(List<SkinTextures> textures) {
        if (textures == null || textures.isEmpty()) {
            return List.of();
        }
        return textures.stream()
                .map(texture -> new TextureProperty("textures", texture.value(), texture.signature()))
                .toList();
    }

    private static Location toPacketLocation(org.bukkit.Location location) {
        return new Location(location.getX(), location.getY(), location.getZ(), location.getYaw(), location.getPitch());
    }

    private static ItemStack itemStack(String itemType) {
        return SpigotConversionUtil.fromBukkitItemStack(bukkitItemStack(itemType, 1));
    }

    private static org.bukkit.inventory.ItemStack bukkitItemStack(String itemType, int amount) {
        Material material = Material.matchMaterial(itemType == null ? "AIR" : itemType);
        if (material == null) {
            material = Material.AIR;
        }
        return new org.bukkit.inventory.ItemStack(material, Math.max(1, Math.min(64, amount)));
    }

    private static String materialName(String material) {
        return material == null || material.isBlank() ? Material.CHEST.name() : material;
    }

    private static String safeProfileName(String raw) {
        String clean = raw == null || raw.isBlank() ? "ReplayNPC" : raw.replaceAll("[^A-Za-z0-9_]", "");
        if (clean.isBlank()) {
            clean = "ReplayNPC";
        }
        return clean.length() <= 16 ? clean : clean.substring(0, 16);
    }

    private static void send(Player viewer, PacketWrapper<?> packet) {
        PacketEvents.getAPI().getPlayerManager().sendPacket(viewer, packet);
    }
}

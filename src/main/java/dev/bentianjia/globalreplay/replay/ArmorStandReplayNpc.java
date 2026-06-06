package dev.bentianjia.globalreplay.replay;

import dev.bentianjia.globalreplay.exclusion.ExclusionService;
import org.bukkit.Location;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.EntityType;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.UUID;

public final class ArmorStandReplayNpc implements ReplayNpc {
    private final UUID playerId;
    private final String playerName;
    private final ArmorStand marker;

    private ArmorStandReplayNpc(UUID playerId, String playerName, ArmorStand marker) {
        this.playerId = playerId;
        this.playerName = playerName;
        this.marker = marker;
    }

    public static ArmorStandReplayNpc spawn(JavaPlugin plugin, UUID playerId, String playerName, String displayName, Location location) {
        ArmorStand stand = (ArmorStand) location.getWorld().spawnEntity(location, EntityType.ARMOR_STAND);
        stand.setMetadata(ExclusionService.REPLAY_NPC_METADATA, new FixedMetadataValue(plugin, true));
        stand.setCustomName(displayName == null || displayName.isBlank() ? playerName : displayName);
        stand.setCustomNameVisible(true);
        stand.setGravity(false);
        stand.setInvulnerable(true);
        stand.setSilent(true);
        stand.setVisible(false);
        stand.setMarker(true);
        return new ArmorStandReplayNpc(playerId, playerName, stand);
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
    public Location location() {
        return marker.getLocation();
    }

    @Override
    public void update(String displayName, Location location) {
        marker.teleport(location);
        if (displayName != null && !displayName.isBlank()) {
            marker.setCustomName(displayName);
        }
    }

    @Override
    public void swingHand(boolean offHand) {
    }

    @Override
    public void setHeldItem(String itemType, boolean offHand) {
    }

    @Override
    public void pickupItem(String itemType, int amount) {
    }

    @Override
    public void dropItem(String itemType, int amount) {
    }

    @Override
    public void interactContainer(boolean open, Location blockLocation, String material) {
    }

    @Override
    public void consume(String itemType, boolean offHand) {
    }

    @Override
    public void remove() {
        marker.remove();
    }
}

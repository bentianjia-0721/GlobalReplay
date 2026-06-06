package dev.bentianjia.globalreplay.replay;

import org.bukkit.Location;

import java.util.UUID;

public interface ReplayNpc {
    UUID playerId();

    String playerName();

    Location location();

    void update(String displayName, Location location);

    void swingHand(boolean offHand);

    void setHeldItem(String itemType, boolean offHand);

    void pickupItem(String itemType, int amount);

    void dropItem(String itemType, int amount);

    void interactContainer(boolean open, Location blockLocation, String material);

    void consume(String itemType, boolean offHand);

    void remove();
}

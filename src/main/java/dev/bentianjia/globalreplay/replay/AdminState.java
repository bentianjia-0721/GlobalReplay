package dev.bentianjia.globalreplay.replay;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public final class AdminState {
    private final Location location;
    private final GameMode gameMode;
    private final ItemStack[] storageContents;
    private final ItemStack[] armorContents;
    private final ItemStack[] extraContents;

    private AdminState(Location location, GameMode gameMode, ItemStack[] storageContents, ItemStack[] armorContents, ItemStack[] extraContents) {
        this.location = location;
        this.gameMode = gameMode;
        this.storageContents = storageContents;
        this.armorContents = armorContents;
        this.extraContents = extraContents;
    }

    public static AdminState capture(Player player) {
        return new AdminState(
                player.getLocation().clone(),
                player.getGameMode(),
                cloneItems(player.getInventory().getStorageContents()),
                cloneItems(player.getInventory().getArmorContents()),
                cloneItems(player.getInventory().getExtraContents())
        );
    }

    public Location location() {
        return location.clone();
    }

    public void restore(Player player) {
        player.getInventory().setStorageContents(cloneItems(storageContents));
        player.getInventory().setArmorContents(cloneItems(armorContents));
        player.getInventory().setExtraContents(cloneItems(extraContents));
        player.setGameMode(gameMode);
        player.teleport(location);
    }

    private static ItemStack[] cloneItems(ItemStack[] items) {
        ItemStack[] clone = new ItemStack[items.length];
        for (int index = 0; index < items.length; index++) {
            clone[index] = items[index] == null ? null : items[index].clone();
        }
        return clone;
    }
}

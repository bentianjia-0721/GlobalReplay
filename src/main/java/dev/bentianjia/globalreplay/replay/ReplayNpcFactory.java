package dev.bentianjia.globalreplay.replay;

import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;
import java.util.UUID;

public final class ReplayNpcFactory {
    private final JavaPlugin plugin;
    private boolean packetEventsAvailable;

    public ReplayNpcFactory(JavaPlugin plugin) {
        this.plugin = plugin;
        reloadAvailability();
    }

    public void reloadAvailability() {
        PluginManager plugins = plugin.getServer().getPluginManager();
        packetEventsAvailable = plugins.isPluginEnabled("packetevents") || plugins.isPluginEnabled("PacketEvents");
        if (packetEventsAvailable) {
            plugin.getLogger().info("PacketEvents detected; replay NPCs will use client-side fake players.");
        } else {
            plugin.getLogger().warning("PacketEvents is not installed; replay NPCs will use ArmorStand fallback markers.");
        }
    }

    public ReplayNpc spawn(Player viewer, UUID playerId, String playerName, String displayName, List<SkinTextures> textures, Location location) {
        if (packetEventsAvailable) {
            try {
                return PacketEventsReplayNpc.spawn(plugin, viewer, playerId, playerName, displayName, textures, location);
            } catch (LinkageError | RuntimeException exception) {
                packetEventsAvailable = false;
                plugin.getLogger().warning("PacketEvents replay NPC failed; falling back to ArmorStand markers: " + exception.getMessage());
            }
        }
        return ArmorStandReplayNpc.spawn(plugin, playerId, playerName, displayName, location);
    }
}

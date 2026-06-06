package dev.bentianjia.globalreplay.exclusion;

import dev.bentianjia.globalreplay.config.ReplayConfig;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

public final class ExclusionService {
    public static final String REPLAY_NPC_METADATA = "globalreplay_npc";

    private final JavaPlugin plugin;
    private final Logger logger;
    private final Set<String> detectedModules = ConcurrentHashMap.newKeySet();
    private ReplayConfig config;

    public ExclusionService(JavaPlugin plugin, ReplayConfig config) {
        this.plugin = plugin;
        this.logger = plugin.getLogger();
        this.config = config;
        rescanModules();
    }

    public void reload(ReplayConfig config) {
        this.config = config;
        rescanModules();
    }

    public void rescanModules() {
        detectedModules.clear();
        PluginManager pluginManager = plugin.getServer().getPluginManager();
        detect(pluginManager, "Citizens");
        detect(pluginManager, "Shopkeepers");
        detect(pluginManager, "MythicMobs");
        detect(pluginManager, "NPCLib");
        detect(pluginManager, "LuckPerms");

        if (detectedModules.isEmpty()) {
            logger.info("No supported fake-player/NPC exclusion hooks detected.");
        } else {
            logger.info("Enabled exclusion hooks: " + String.join(", ", detectedModules));
        }
    }

    public boolean isExcluded(Entity entity) {
        UUID uuid = entity.getUniqueId();
        if (config.excludedEntityUuids().contains(uuid)) {
            return true;
        }

        String name = entity.getName();
        if (name != null && config.excludedEntityNames().contains(name.toLowerCase(Locale.ROOT))) {
            return true;
        }

        if (entity.hasMetadata(REPLAY_NPC_METADATA)) {
            return true;
        }

        if (entity instanceof Player player && player.hasPermission("globalreplay.exempt")) {
            return true;
        }

        if (entity.hasMetadata("NPC")
                || entity.hasMetadata("shopkeeper")
                || entity.hasMetadata("Shopkeeper")
                || entity.hasMetadata("MYTHIC_MOB")
                || entity.hasMetadata("MythicMob")
                || entity.hasMetadata("mythicmob")
                || entity.hasMetadata("NPCLib")
                || entity.hasMetadata("npc-lib")) {
            return true;
        }

        String lowerName = name == null ? "" : name.toLowerCase(Locale.ROOT);
        if (lowerName.startsWith("fakeplayer_")
                || lowerName.startsWith("carpet_")
                || lowerName.startsWith("[fake]")
                || lowerName.startsWith("bot_")) {
            return true;
        }

        if (hasSuspiciousPersistentKey(entity.getPersistentDataContainer())) {
            return true;
        }

        return entity.getScoreboardTags().stream().anyMatch(tag -> {
            String lower = tag.toLowerCase(Locale.ROOT);
            return lower.contains("mythicmob")
                    || lower.contains("shopkeeper")
                    || lower.contains("npclib")
                    || lower.contains("citizens");
        });
    }

    private boolean hasSuspiciousPersistentKey(PersistentDataContainer container) {
        for (NamespacedKey key : container.getKeys()) {
            String namespace = key.getNamespace().toLowerCase(Locale.ROOT);
            String value = key.getKey().toLowerCase(Locale.ROOT);
            if (namespace.contains("shopkeepers")
                    || namespace.contains("mythic")
                    || namespace.contains("npclib")
                    || value.contains("shopkeeper")
                    || value.contains("mythicmob")
                    || value.contains("npc")) {
                return true;
            }
        }
        return false;
    }

    private void detect(PluginManager pluginManager, String pluginName) {
        if (pluginManager.isPluginEnabled(pluginName)) {
            detectedModules.add(pluginName);
        }
    }
}

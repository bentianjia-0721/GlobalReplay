package dev.bentianjia.globalreplay.config;

import org.bukkit.ChatColor;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

public final class ReplayConfig {
    private final int flushIntervalSeconds;
    private final AutoDelete autoDelete;
    private final Set<String> excludedEntityNames;
    private final Set<UUID> excludedEntityUuids;
    private final String prefix;

    private ReplayConfig(
            int flushIntervalSeconds,
            AutoDelete autoDelete,
            Set<String> excludedEntityNames,
            Set<UUID> excludedEntityUuids,
            String prefix
    ) {
        this.flushIntervalSeconds = flushIntervalSeconds;
        this.autoDelete = autoDelete;
        this.excludedEntityNames = excludedEntityNames;
        this.excludedEntityUuids = excludedEntityUuids;
        this.prefix = prefix;
    }

    public static ReplayConfig load(JavaPlugin plugin) {
        FileConfiguration config = plugin.getConfig();

        Set<String> names = new HashSet<>();
        for (String name : config.getStringList("recording.excluded-entity-names")) {
            names.add(name.toLowerCase(Locale.ROOT));
        }

        Set<UUID> uuids = new HashSet<>();
        for (String rawUuid : config.getStringList("recording.excluded-entity-uuids")) {
            try {
                uuids.add(UUID.fromString(rawUuid));
            } catch (IllegalArgumentException ignored) {
                plugin.getLogger().warning("Ignoring invalid UUID in recording.excluded-entity-uuids: " + rawUuid);
            }
        }

        AutoDelete autoDelete = new AutoDelete(
                config.getBoolean("auto-delete.enabled", true),
                config.getInt("auto-delete.keep-full-quality-hours", 24),
                config.getInt("auto-delete.keep-low-quality-days", 7),
                config.getInt("auto-delete.delete-after-days", 30)
        );

        return new ReplayConfig(
                Math.max(1, config.getInt("storage.flush-interval-seconds", 30)),
                autoDelete,
                Set.copyOf(names),
                Set.copyOf(uuids),
                color(config.getString("prefix", "&8[&bGlobalReplay&8]&r "))
        );
    }

    public int flushIntervalSeconds() {
        return flushIntervalSeconds;
    }

    public AutoDelete autoDelete() {
        return autoDelete;
    }

    public Set<String> excludedEntityNames() {
        return excludedEntityNames;
    }

    public Set<UUID> excludedEntityUuids() {
        return excludedEntityUuids;
    }

    public String prefix() {
        return prefix;
    }

    public String message(String message) {
        return prefix + color(message);
    }

    private static String color(String text) {
        return ChatColor.translateAlternateColorCodes('&', text == null ? "" : text);
    }

    public record AutoDelete(boolean enabled, int keepFullQualityHours, int keepLowQualityDays, int deleteAfterDays) {
    }
}

package dev.bentianjia.globalreplay.cleanup;

import dev.bentianjia.globalreplay.config.ReplayConfig;
import dev.bentianjia.globalreplay.storage.ReplayStorage;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.Duration;
import java.time.Instant;
import java.util.logging.Level;

public final class AutoDeleteService {
    private final JavaPlugin plugin;
    private final ReplayStorage storage;
    private BukkitTask task;
    private ReplayConfig config;

    public AutoDeleteService(JavaPlugin plugin, ReplayStorage storage, ReplayConfig config) {
        this.plugin = plugin;
        this.storage = storage;
        this.config = config;
    }

    public void reload(ReplayConfig config) {
        this.config = config;
    }

    public void start() {
        stop();
        task = plugin.getServer().getScheduler().runTaskTimerAsynchronously(plugin, this::cleanupQuietly, 20L * 60L, 20L * 60L * 60L);
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
    }

    private void cleanupQuietly() {
        if (!config.autoDelete().enabled()) {
            return;
        }

        try {
            cleanup();
        } catch (IOException exception) {
            plugin.getLogger().log(Level.WARNING, "Failed to clean old replay shards", exception);
        }
    }

    private void cleanup() throws IOException {
        if (!Files.isDirectory(storage.recordingsDirectory())) {
            return;
        }

        Instant cutoff = Instant.now().minus(Duration.ofDays(Math.max(1, config.autoDelete().deleteAfterDays())));
        try (var stream = Files.walk(storage.recordingsDirectory())) {
            stream.filter(path -> path.getFileName().toString().endsWith(".replay.lz4"))
                    .forEach(path -> {
                        try {
                            BasicFileAttributes attributes = Files.readAttributes(path, BasicFileAttributes.class);
                            if (attributes.lastModifiedTime().toInstant().isBefore(cutoff)) {
                                Files.deleteIfExists(path);
                            }
                        } catch (IOException exception) {
                            plugin.getLogger().log(Level.WARNING, "Failed to delete old replay shard: " + path, exception);
                        }
                    });
        }
    }
}

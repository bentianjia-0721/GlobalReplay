package dev.bentianjia.globalreplay.storage;

import dev.bentianjia.globalreplay.config.ReplayConfig;
import dev.bentianjia.globalreplay.util.TimeFormats;
import dev.bentianjia.globalreplay.util.WorldKeys;
import net.jpountz.lz4.LZ4Compressor;
import net.jpountz.lz4.LZ4Factory;
import net.jpountz.lz4.LZ4FastDecompressor;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

public final class ReplayStorage {
    private static final byte[] MAGIC = "GRP1\n".getBytes(StandardCharsets.US_ASCII);

    private final JavaPlugin plugin;
    private final Path recordingsDirectory;
    private final Path tempDirectory;
    private final ConcurrentLinkedQueue<ReplayRecord> pending = new ConcurrentLinkedQueue<>();
    private final Map<Path, Long> tempShardLastUse = new ConcurrentHashMap<>();
    private final LZ4Factory lz4Factory = LZ4Factory.fastestInstance();
    private BukkitTask flushTask;

    public ReplayStorage(JavaPlugin plugin) {
        this.plugin = plugin;
        this.recordingsDirectory = plugin.getDataFolder().toPath().resolve("recordings");
        this.tempDirectory = plugin.getDataFolder().toPath().resolve("temp");
    }

    public void start(ReplayConfig config) {
        stopTaskOnly();
        long intervalTicks = Math.max(20L, config.flushIntervalSeconds() * 20L);
        flushTask = plugin.getServer().getScheduler().runTaskTimerAsynchronously(
                plugin,
                this::flushQuietly,
                intervalTicks,
                intervalTicks
        );
    }

    public void stop() {
        stopTaskOnly();
        flushQuietly();
    }

    public void enqueue(ReplayRecord record) {
        pending.add(record);
    }

    public Path recordingsDirectory() {
        return recordingsDirectory;
    }

    public Path tempShardPath(String dimension, LocalDateTime time) {
        return tempDirectory
                .resolve(WorldKeys.sanitize(dimension))
                .resolve(time.format(TimeFormats.SHARD_HOUR) + ".replay.tmp");
    }

    public void deleteTempShardLater(String dimension, LocalDateTime time, long delayTicks) {
        Path tempShard = tempShardPath(dimension, time);
        long idleMillis = delayTicks * 50L;
        scheduleTempShardDeleteWhenIdle(tempShard, delayTicks, idleMillis);
    }

    private void scheduleTempShardDeleteWhenIdle(Path tempShard, long delayTicks, long idleMillis) {
        plugin.getServer().getScheduler().runTaskLaterAsynchronously(plugin, () -> {
            try {
                long lastUse = tempShardLastUse.getOrDefault(tempShard, 0L);
                long idleFor = System.currentTimeMillis() - lastUse;
                if (lastUse > 0L && idleFor < idleMillis) {
                    long remainingTicks = Math.max(20L, (idleMillis - idleFor + 49L) / 50L);
                    scheduleTempShardDeleteWhenIdle(tempShard, remainingTicks, idleMillis);
                    return;
                }

                Files.deleteIfExists(tempShard);
                tempShardLastUse.remove(tempShard);
                deleteEmptyParents(tempShard.getParent());
            } catch (IOException exception) {
                plugin.getLogger().log(Level.WARNING, "Failed to delete temporary replay cache: " + tempShard, exception);
            }
        }, delayTicks);
    }

    public List<String> listShardNames(String dimension) throws IOException {
        Path directory = recordingsDirectory.resolve(WorldKeys.sanitize(dimension));
        if (!Files.isDirectory(directory)) {
            return List.of();
        }

        try (var stream = Files.list(directory)) {
            return stream
                    .filter(path -> path.getFileName().toString().endsWith(".replay.lz4"))
                    .sorted(Comparator.comparing(path -> path.getFileName().toString()))
                    .map(path -> path.getFileName().toString())
                    .toList();
        }
    }

    public List<ReplayRecord> readShard(String dimension, LocalDateTime time) throws IOException {
        Path shard = shardPath(dimension, time);
        if (!Files.isRegularFile(shard)) {
            return List.of();
        }

        Path tempShard = tempShardPath(dimension, time);
        if (isUsableTempShard(shard, tempShard)) {
            touchTempShard(tempShard);
            return readTempShard(tempShard);
        }

        List<ReplayRecord> records = new ArrayList<>();
        StringBuilder decompressedLines = new StringBuilder();
        LZ4FastDecompressor decompressor = lz4Factory.fastDecompressor();

        try (DataInputStream input = new DataInputStream(new BufferedInputStream(Files.newInputStream(shard)))) {
            byte[] magic = input.readNBytes(MAGIC.length);
            if (!Arrays.equals(magic, MAGIC)) {
                throw new IOException("Invalid replay shard header: " + shard);
            }

            while (true) {
                int uncompressedLength;
                int compressedLength;
                try {
                    uncompressedLength = input.readInt();
                    compressedLength = input.readInt();
                } catch (EOFException eof) {
                    break;
                }

                if (uncompressedLength < 0 || compressedLength < 0) {
                    throw new IOException("Invalid replay chunk length in " + shard);
                }

                byte[] compressed = input.readNBytes(compressedLength);
                if (compressed.length != compressedLength) {
                    throw new EOFException("Unexpected end of replay chunk in " + shard);
                }

                byte[] restored = new byte[uncompressedLength];
                decompressor.decompress(compressed, 0, restored, 0, uncompressedLength);
                String chunk = new String(restored, StandardCharsets.UTF_8);
                decompressedLines.append(chunk);
                for (String line : chunk.split("\n")) {
                    if (!line.isBlank()) {
                        ReplayRecord.fromLine(line).ifPresent(records::add);
                    }
                }
            }
        }

        records.sort(Comparator.comparingLong(ReplayRecord::timestamp));
        writeTempShard(tempShard, decompressedLines.toString());
        touchTempShard(tempShard);
        return records;
    }

    private boolean isUsableTempShard(Path shard, Path tempShard) throws IOException {
        return Files.isRegularFile(tempShard)
                && Files.getLastModifiedTime(tempShard).toMillis() >= Files.getLastModifiedTime(shard).toMillis();
    }

    private List<ReplayRecord> readTempShard(Path tempShard) throws IOException {
        List<ReplayRecord> records = new ArrayList<>();
        for (String line : Files.readAllLines(tempShard, StandardCharsets.UTF_8)) {
            if (!line.isBlank()) {
                ReplayRecord.fromLine(line).ifPresent(records::add);
            }
        }
        records.sort(Comparator.comparingLong(ReplayRecord::timestamp));
        return records;
    }

    private void writeTempShard(Path tempShard, String decompressedLines) throws IOException {
        Files.createDirectories(tempShard.getParent());
        Files.writeString(
                tempShard,
                decompressedLines,
                StandardCharsets.UTF_8,
                java.nio.file.StandardOpenOption.CREATE,
                java.nio.file.StandardOpenOption.TRUNCATE_EXISTING
        );
    }

    private void touchTempShard(Path tempShard) {
        tempShardLastUse.put(tempShard, System.currentTimeMillis());
    }

    private void stopTaskOnly() {
        if (flushTask != null) {
            flushTask.cancel();
            flushTask = null;
        }
    }

    private void flushQuietly() {
        try {
            flush();
        } catch (IOException exception) {
            plugin.getLogger().log(Level.SEVERE, "Failed to flush replay records", exception);
        }
    }

    public void flush() throws IOException {
        List<ReplayRecord> drained = new ArrayList<>();
        ReplayRecord record;
        while ((record = pending.poll()) != null) {
            drained.add(record);
        }
        if (drained.isEmpty()) {
            return;
        }

        Map<Path, List<ReplayRecord>> grouped = new HashMap<>();
        for (ReplayRecord replayRecord : drained) {
            Path shard = shardPath(replayRecord.world(), replayRecord.timestamp());
            grouped.computeIfAbsent(shard, ignored -> new ArrayList<>()).add(replayRecord);
        }

        for (Map.Entry<Path, List<ReplayRecord>> entry : grouped.entrySet()) {
            writeChunk(entry.getKey(), entry.getValue());
        }
    }

    private void writeChunk(Path shard, List<ReplayRecord> records) throws IOException {
        Files.createDirectories(shard.getParent());

        boolean newFile = !Files.exists(shard) || Files.size(shard) == 0L;
        StringBuilder builder = new StringBuilder();
        for (ReplayRecord record : records) {
            builder.append(record.toLine()).append('\n');
        }

        byte[] raw = builder.toString().getBytes(StandardCharsets.UTF_8);
        byte[] compressed = compress(raw);

        try (DataOutputStream output = new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(
                shard,
                java.nio.file.StandardOpenOption.CREATE,
                java.nio.file.StandardOpenOption.APPEND
        )))) {
            if (newFile) {
                output.write(MAGIC);
            }
            output.writeInt(raw.length);
            output.writeInt(compressed.length);
            output.write(compressed);
        }
    }

    private byte[] compress(byte[] raw) {
        LZ4Compressor compressor = lz4Factory.fastCompressor();
        byte[] output = new byte[compressor.maxCompressedLength(raw.length)];
        int compressedLength = compressor.compress(raw, 0, raw.length, output, 0, output.length);
        return Arrays.copyOf(output, compressedLength);
    }

    private Path shardPath(String dimension, long timestamp) {
        return recordingsDirectory
                .resolve(WorldKeys.sanitize(dimension))
                .resolve(TimeFormats.formatShardHour(timestamp) + ".replay.lz4");
    }

    private Path shardPath(String dimension, LocalDateTime time) {
        return recordingsDirectory
                .resolve(WorldKeys.sanitize(dimension))
                .resolve(time.format(TimeFormats.SHARD_HOUR) + ".replay.lz4");
    }

    private void deleteEmptyParents(Path directory) throws IOException {
        Path current = directory;
        while (current != null && current.startsWith(tempDirectory) && !current.equals(tempDirectory)) {
            try (var entries = Files.list(current)) {
                if (entries.findAny().isPresent()) {
                    break;
                }
            }
            Files.deleteIfExists(current);
            current = current.getParent();
        }
    }
}

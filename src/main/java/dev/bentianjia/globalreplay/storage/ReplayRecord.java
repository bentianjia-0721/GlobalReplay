package dev.bentianjia.globalreplay.storage;

import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

public record ReplayRecord(long timestamp, String world, RecordType type, Map<String, String> data) {
    public static ReplayRecord of(String world, RecordType type, Map<String, String> data) {
        return new ReplayRecord(System.currentTimeMillis(), world, type, data);
    }

    public ReplayRecord {
        data = Collections.unmodifiableMap(new LinkedHashMap<>(data));
    }

    public String toLine() {
        return timestamp + "\t" + encode(world) + "\t" + type.name() + "\t" + encodeData(data);
    }

    public static Optional<ReplayRecord> fromLine(String line) {
        String[] parts = line.split("\t", 4);
        if (parts.length != 4) {
            return Optional.empty();
        }

        try {
            long timestamp = Long.parseLong(parts[0]);
            String world = decode(parts[1]);
            RecordType type = RecordType.valueOf(parts[2]);
            return Optional.of(new ReplayRecord(timestamp, world, type, decodeData(parts[3])));
        } catch (RuntimeException ignored) {
            return Optional.empty();
        }
    }

    private static String encodeData(Map<String, String> data) {
        StringBuilder builder = new StringBuilder();
        boolean first = true;
        for (Map.Entry<String, String> entry : data.entrySet()) {
            if (!first) {
                builder.append('&');
            }
            first = false;
            builder.append(encode(entry.getKey())).append('=').append(encode(entry.getValue()));
        }
        return builder.toString();
    }

    private static Map<String, String> decodeData(String encoded) {
        Map<String, String> data = new LinkedHashMap<>();
        if (encoded.isBlank()) {
            return data;
        }

        for (String pair : encoded.split("&")) {
            int split = pair.indexOf('=');
            if (split <= 0) {
                continue;
            }
            data.put(decode(pair.substring(0, split)), decode(pair.substring(split + 1)));
        }
        return data;
    }

    private static String encode(String raw) {
        return URLEncoder.encode(raw == null ? "" : raw, StandardCharsets.UTF_8);
    }

    private static String decode(String encoded) {
        return URLDecoder.decode(encoded, StandardCharsets.UTF_8);
    }
}

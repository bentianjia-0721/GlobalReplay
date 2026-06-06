package dev.bentianjia.globalreplay.util;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Optional;

public final class TimeFormats {
    public static final DateTimeFormatter COMMAND_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH:mm");
    public static final DateTimeFormatter SHARD_HOUR = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH");

    private TimeFormats() {
    }

    public static Optional<LocalDateTime> parseCommandTime(String raw) {
        try {
            return Optional.of(LocalDateTime.parse(raw, COMMAND_TIME));
        } catch (DateTimeParseException ignored) {
            return Optional.empty();
        }
    }

    public static long toEpochMillis(LocalDateTime time) {
        return time.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }

    public static LocalDateTime fromEpochMillis(long millis) {
        return LocalDateTime.ofInstant(Instant.ofEpochMilli(millis), ZoneId.systemDefault());
    }

    public static String formatCommandTime(long millis) {
        return fromEpochMillis(millis).format(COMMAND_TIME);
    }

    public static String formatShardHour(long millis) {
        return fromEpochMillis(millis).format(SHARD_HOUR);
    }
}

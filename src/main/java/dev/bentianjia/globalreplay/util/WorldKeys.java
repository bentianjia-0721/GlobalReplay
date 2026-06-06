package dev.bentianjia.globalreplay.util;

import org.bukkit.Bukkit;
import org.bukkit.World;

import java.util.Locale;
import java.util.Optional;

public final class WorldKeys {
    private WorldKeys() {
    }

    public static String fromWorld(World world) {
        String name = world.getName();
        if (name.equalsIgnoreCase("world")) {
            return "overworld";
        }
        if (name.equalsIgnoreCase("world_nether")) {
            return "nether";
        }
        if (name.equalsIgnoreCase("world_the_end")) {
            return "the_end";
        }
        return sanitize(name);
    }

    public static Optional<World> findWorld(String dimension) {
        World direct = Bukkit.getWorld(dimension);
        if (direct != null) {
            return Optional.of(direct);
        }

        String normalized = dimension.toLowerCase(Locale.ROOT);
        World.Environment environment = switch (normalized) {
            case "overworld" -> World.Environment.NORMAL;
            case "nether" -> World.Environment.NETHER;
            case "the_end", "end" -> World.Environment.THE_END;
            default -> null;
        };

        if (environment == null) {
            return Optional.empty();
        }

        return Bukkit.getWorlds().stream()
                .filter(world -> world.getEnvironment() == environment)
                .findFirst();
    }

    public static String sanitize(String raw) {
        return raw.replaceAll("[<>:\"/\\\\|?*]", "_");
    }
}

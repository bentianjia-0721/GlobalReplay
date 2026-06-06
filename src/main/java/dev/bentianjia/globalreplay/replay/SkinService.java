package dev.bentianjia.globalreplay.replay;

import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public final class SkinService {
    private static final Pattern TEXTURES_PROPERTY = Pattern.compile(
            "\"name\"\\s*:\\s*\"textures\"\\s*,\\s*\"value\"\\s*:\\s*\"([^\"]+)\"\\s*,\\s*\"signature\"\\s*:\\s*\"([^\"]+)\"",
            Pattern.DOTALL
    );

    private final JavaPlugin plugin;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();
    private final Map<UUID, List<SkinTextures>> cache = new ConcurrentHashMap<>();

    public SkinService(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public void prefetch(Collection<UUID> playerIds) {
        for (UUID playerId : playerIds.stream().distinct().collect(Collectors.toList())) {
            cache.computeIfAbsent(playerId, this::fetchTexturesQuietly);
        }
    }

    public List<SkinTextures> textures(UUID playerId) {
        return cache.getOrDefault(playerId, List.of());
    }

    private List<SkinTextures> fetchTexturesQuietly(UUID playerId) {
        try {
            return fetchTextures(playerId);
        } catch (IOException | InterruptedException exception) {
            if (exception instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            plugin.getLogger().fine("Failed to fetch Mojang skin for " + playerId + ": " + exception.getMessage());
            return List.of();
        }
    }

    private List<SkinTextures> fetchTextures(UUID playerId) throws IOException, InterruptedException {
        String undashed = playerId.toString().replace("-", "");
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("https://sessionserver.mojang.com/session/minecraft/profile/" + undashed + "?unsigned=false"))
                .timeout(Duration.ofSeconds(8))
                .GET()
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            return List.of();
        }

        Matcher matcher = TEXTURES_PROPERTY.matcher(response.body());
        if (!matcher.find()) {
            return List.of();
        }

        return List.of(new SkinTextures(matcher.group(1), matcher.group(2)));
    }
}

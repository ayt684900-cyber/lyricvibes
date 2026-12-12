package com.lyricvibes;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;

/** Looks up synced lyrics on LRCLIB (https://lrclib.net), a free community lyrics database. */
public final class LrcLibClient {
    public record Result(String artist, String title, String lrc) {}

    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(8))
            .build();

    private LrcLibClient() {}

    /** Completes with null if nothing with synced lyrics was found. */
    public static CompletableFuture<Result> search(String query) {
        URI uri = URI.create("https://lrclib.net/api/search?q=" + URLEncoder.encode(query, StandardCharsets.UTF_8));
        HttpRequest request = HttpRequest.newBuilder(uri)
                .header("User-Agent", "LyricVibes/0.1.0 (Minecraft Fabric mod)")
                .timeout(Duration.ofSeconds(10))
                .GET()
                .build();

        return HTTP.sendAsync(request, HttpResponse.BodyHandlers.ofString())
                .thenApply(response -> {
                    if (response.statusCode() != 200) {
                        throw new IllegalStateException("LRCLIB returned " + response.statusCode());
                    }
                    JsonElement root = JsonParser.parseString(response.body());
                    if (!root.isJsonArray()) return null;
                    JsonArray array = root.getAsJsonArray();
                    for (JsonElement element : array) {
                        if (!element.isJsonObject()) continue;
                        JsonObject obj = element.getAsJsonObject();
                        String lrc = str(obj, "syncedLyrics");
                        if (lrc == null || lrc.isBlank()) continue;
                        String artist = str(obj, "artistName");
                        String title = str(obj, "trackName");
                        return new Result(artist == null ? "" : artist, title == null ? query : title, lrc);
                    }
                    return null;
                });
    }

    private static String str(JsonObject obj, String key) {
        JsonElement e = obj.get(key);
        if (e == null || e.isJsonNull()) return null;
        return e.getAsString();
    }
}

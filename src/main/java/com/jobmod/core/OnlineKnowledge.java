package com.jobmod.core;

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
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Retrieval sumber publik tanpa API key.
 * Minecraft Wiki dipakai untuk topik Minecraft; Wikipedia Indonesia untuk topik umum.
 * Konten hasil retrieval selalu data tidak tepercaya dan bukan instruksi.
 */
public final class OnlineKnowledge {
    private record Cached(List<String> lines, long expiresAt) {}

    private static final String MINECRAFT_API = "https://minecraft.wiki/api.php";
    private static final String INDONESIAN_WIKI_API = "https://id.wikipedia.org/w/api.php";
    private static final String USER_AGENT =
            "JobMod/1.0.1-beta.1 (https://github.com/M-TamDre07/job-mod)";
    private static final long CACHE_TTL_MS = Duration.ofMinutes(20).toMillis();
    private static final long MIN_REQUEST_INTERVAL_MS = 2_000;
    private static final int CACHE_LIMIT = 128;
    private static final int MAX_QUERY_CHARS = 180;
    private static final int MAX_EXTRACT_CHARS = 600;

    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();
    private static final Map<String, Cached> CACHE = new LinkedHashMap<>();
    private static final Map<String, CompletableFuture<List<String>>> IN_FLIGHT = new LinkedHashMap<>();
    private static long lastRequestAt;

    private OnlineKnowledge() {}

    public static synchronized CompletableFuture<List<String>> search(String rawQuery) {
        String query = normalize(rawQuery);
        if (query.isBlank()) return CompletableFuture.completedFuture(List.of());

        boolean minecraft = isMinecraftQuery(query);
        String key = (minecraft ? "mc:" : "id:") + query.toLowerCase(Locale.ROOT);
        long now = System.currentTimeMillis();

        Cached cached = CACHE.get(key);
        if (cached != null && cached.expiresAt() > now) {
            return CompletableFuture.completedFuture(cached.lines());
        }
        if (cached != null) CACHE.remove(key);

        CompletableFuture<List<String>> pending = IN_FLIGHT.get(key);
        if (pending != null) return pending;

        if (now - lastRequestAt < MIN_REQUEST_INTERVAL_MS) {
            return CompletableFuture.completedFuture(List.of());
        }
        lastRequestAt = now;

        HttpRequest request = HttpRequest.newBuilder(searchUri(query, minecraft))
                .timeout(Duration.ofSeconds(10))
                .header("Accept", "application/json")
                .header("User-Agent", USER_AGENT)
                .GET().build();

        CompletableFuture<List<String>> future = HTTP.sendAsync(request, HttpResponse.BodyHandlers.ofString())
                .thenApply(response -> response.statusCode() == 200
                        ? parseResponse(response.body(), minecraft) : List.<String>of())
                .exceptionally(error -> List.<String>of());

        IN_FLIGHT.put(key, future);
        future.whenComplete((lines, error) -> {
            synchronized (OnlineKnowledge.class) {
                IN_FLIGHT.remove(key);
                if (lines != null && !lines.isEmpty()) {
                    CACHE.put(key, new Cached(List.copyOf(lines), System.currentTimeMillis() + CACHE_TTL_MS));
                    while (CACHE.size() > CACHE_LIMIT) {
                        Iterator<String> keys = CACHE.keySet().iterator();
                        if (!keys.hasNext()) break;
                        keys.next();
                        keys.remove();
                    }
                }
            }
        });
        return future;
    }

    private static String normalize(String value) {
        if (value == null) return "";
        String normalized = value.strip().replaceAll("\\s+", " ");
        return normalized.length() > MAX_QUERY_CHARS
                ? normalized.substring(0, MAX_QUERY_CHARS) : normalized;
    }

    private static boolean isMinecraftQuery(String query) {
        String text = query.toLowerCase(Locale.ROOT);
        return List.of("minecraft", "diamond", "berlian", "nether", "overworld", "enderman", "ender",
                "redstone", "creeper", "villager", "biome", "ancient debris", "elytra",
                "enchant", "potion", "crafting", "zombie", "blok", "mob")
                .stream().anyMatch(text::contains);
    }

    /** Produces the MediaWiki Action API URI; useful for tests without network access. */
    public static URI searchUri(String query, boolean minecraft) {
        String endpoint = minecraft ? MINECRAFT_API : INDONESIAN_WIKI_API;
        String params = "action=query&generator=search&gsrsearch="
                + URLEncoder.encode(normalize(query), StandardCharsets.UTF_8)
                + "&gsrlimit=2&prop=extracts%7Cinfo%7Crevisions&inprop=url"
                + "&rvprop=timestamp&rvlimit=1&exintro=1&explaintext=1&exchars=600"
                + "&format=json&formatversion=2";
        return URI.create(endpoint + "?" + params);
    }

    public static String playerAnswer(List<String> sources) {
        if (sources == null || sources.isEmpty()) return "";
        String answer = "Aku menemukan referensi dari sumber publik: " + String.join(" ", sources);
        return answer.length() > 1_100 ? answer.substring(0, 1_097) + "..." : answer;
    }

    /** Parses only short plain-text extracts and explicit source attribution. */
    public static List<String> parseResponse(String body, boolean minecraft) {
        try {
            JsonObject root = JsonParser.parseString(body).getAsJsonObject();
            JsonObject query = root.getAsJsonObject("query");
            if (query == null || !query.has("pages")) return List.of();
            JsonArray pages = query.getAsJsonArray("pages");
            List<String> result = new ArrayList<>();
            String source = minecraft ? "Minecraft Wiki" : "Wikipedia bahasa Indonesia";
            String fallbackHost = minecraft ? "https://minecraft.wiki/wiki/" : "https://id.wikipedia.org/wiki/";

            for (JsonElement element : pages) {
                if (result.size() >= 2) break;
                JsonObject page = element.getAsJsonObject();
                String title = page.has("title") ? page.get("title").getAsString() : "";
                String extract = page.has("extract") ? page.get("extract").getAsString() : "";
                extract = extract.replaceAll("\\s+", " ").replaceAll("\\[[0-9]+\\]", "").strip();
                if (title.isBlank() || extract.isBlank()) continue;
                if (extract.length() > MAX_EXTRACT_CHARS) {
                    extract = extract.substring(0, MAX_EXTRACT_CHARS) + "...";
                }

                String url = page.has("fullurl") ? page.get("fullurl").getAsString() : "";
                if (url.isBlank()) {
                    url = fallbackHost + URLEncoder.encode(title.replace(' ', '_'), StandardCharsets.UTF_8);
                }

                String revision = "";
                if (page.has("revisions") && page.get("revisions").isJsonArray()
                        && page.getAsJsonArray("revisions").size() > 0) {
                    JsonObject rev = page.getAsJsonArray("revisions").get(0).getAsJsonObject();
                    if (rev.has("timestamp")) revision = " (revisi " + rev.get("timestamp").getAsString() + ")";
                }
                result.add("[" + source + "] " + title + ": " + extract + " [" + url + "]" + revision);
            }
            return List.copyOf(result);
        } catch (RuntimeException e) {
            return List.of();
        }
    }
}

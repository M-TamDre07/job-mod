package com.jobmod.core;

import com.google.gson.Gson;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Small, version-tagged metadata index derived from public Minecraft asset paths.
 * This is metadata for prompting and classification, not a replacement for live registries.
 */
public final class MinecraftEntityKnowledge {
    public static final class Dataset {
        public int schemaVersion;
        public String datasetVersion;
        public Source source;
        public List<Profile> profiles = List.of();
    }
    public static final class Source {
        public String repository;
        public String ref;
        public List<String> paths = List.of();
        public List<String> gameplayReferences = List.of();
        public String purpose;
    }
    public static final class Profile {
        public String id;
        public String textureGroup;
        public String translationKey;
        public String category;
        public String socialPolicy;
        public List<String> terms = List.of();
        public String summary;
    }

    private static final Dataset DATASET = load();
    private static final Map<String, Profile> BY_ID = index();

    private MinecraftEntityKnowledge() {}

    private static Dataset load() {
        try (InputStream in = MinecraftEntityKnowledge.class.getResourceAsStream(
                "/job_mod/knowledge/minecraft_entities_26_4_1.json")) {
            if (in == null) return new Dataset();
            Dataset parsed = new Gson().fromJson(new InputStreamReader(in, StandardCharsets.UTF_8), Dataset.class);
            return parsed == null ? new Dataset() : parsed;
        } catch (Exception ignored) {
            return new Dataset();
        }
    }

    private static Map<String, Profile> index() {
        Map<String, Profile> out = new HashMap<>();
        for (Profile profile : DATASET.profiles) {
            if (profile != null && profile.id != null && !profile.id.isBlank()) out.put(profile.id, profile);
        }
        return Collections.unmodifiableMap(out);
    }

    public static int size() { return BY_ID.size(); }
    public static String datasetVersion() { return DATASET.datasetVersion == null ? "unknown" : DATASET.datasetVersion; }
    public static Source datasetSource() { return DATASET.source == null ? new Source() : DATASET.source; }
    public static Optional<Profile> find(String registryId) { return Optional.ofNullable(BY_ID.get(registryId)); }
    public static Collection<Profile> profiles() { return BY_ID.values(); }

    /** Keyword match for a curated fact; caller must verify that the entity exists in the live game registry. */
    public static Optional<Profile> matchQuestion(String message) {
        String text = " " + normalize(message) + " ";
        Profile best = null;
        int bestScore = 0;
        for (Profile profile : BY_ID.values()) {
            int score = 0;
            for (String term : profile.terms) {
                String normalized = normalize(term);
                if (!normalized.isEmpty() && (text.contains(" " + normalized + " ") || text.contains(" " + normalized + "nya "))) {
                    score += normalized.contains(" ") ? 2 : 1;
                }
            }
            if (score > bestScore) {
                best = profile;
                bestScore = score;
            }
        }
        return Optional.ofNullable(best);
    }

    public static String normalize(String value) {
        return value.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", " ").trim();
    }
}

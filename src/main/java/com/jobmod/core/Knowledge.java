package com.jobmod.core;

import com.google.gson.Gson;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Basis pengetahuan Minecraft 1.20.1 (job_mod/knowledge.json) dengan pencarian kata kunci. */
public final class Knowledge {
    public record Entry(String keys, String answer) {}
    private static final List<Entry> ENTRIES = load();
    private Knowledge() {}

    private static List<Entry> load() {
        try (InputStream in = Knowledge.class.getResourceAsStream("/job_mod/knowledge.json")) {
            if (in == null) return List.of();
            return List.of(new Gson().fromJson(new InputStreamReader(in, StandardCharsets.UTF_8), Entry[].class));
        } catch (IOException | RuntimeException e) { return List.of(); }
    }

    public static int size() { return ENTRIES.size(); }
    public static boolean isQuestion(String message) {
        String t = message.toLowerCase(Locale.ROOT);
        return t.contains("?") || t.matches(".*\\b(apa|apakah|bagaimana|gimana|cara|berapa|kenapa|dimana|di mana|tips|resep)\\b.*");
    }

    /** Kunci: subjek wajib muncul; kata pendukung menambah skor. Kosong bila tidak cocok. */
    public static Optional<String> answer(String message) {
        String t = " " + message.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", " ").trim() + " ";
        String best = null; int bestScore = 0;
        for (Entry e : ENTRIES) {
            String[] parts = e.keys().split("\\|", 2);
            int subject = hits(t, parts[0]);
            if (subject == 0) continue;
            int score = subject * 3 + (parts.length > 1 ? hits(t, parts[1]) : 0);
            if (score > bestScore) { bestScore = score; best = e.answer(); }
        }
        return Optional.ofNullable(best);
    }

    private static int hits(String text, String words) {
        int score = 0;
        for (String w : words.split(",")) {
            if (text.contains(" " + w + " ") || text.contains(" " + w + "nya ")) score += w.contains(" ") ? 2 : 1;
        }
        return score;
    }
}

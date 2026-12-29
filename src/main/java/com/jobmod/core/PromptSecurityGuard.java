package com.jobmod.core;

import java.util.*;
import java.util.regex.Pattern;

/** Penjaga keamanan keluaran LLM dan input pengguna. */
public final class PromptSecurityGuard {
    private static final Set<String> ALLOWED_SKILLS = Set.of("mining", "farming", "animal_husbandry", "construction",
            "crafting", "smelting", "exploration", "navigation", "inventory", "trading", "combat_defense",
            "torch_lighting", "campsite", "horse_management", "dimension_survival");
    private static final Pattern DANGEROUS_PATTERN = Pattern.compile(
            "(?i)(runtime\\.getruntime|processbuilder|cmd\\.exe|/bin/sh|bash\\s+-c|system\\.exit|class\\.forname|\\$\\{|file://|\\.\\./|drop\\s+table|;--)");

    public boolean isInputSafe(String text) {
        return text != null && text.length() <= 600 && !DANGEROUS_PATTERN.matcher(text).find();
    }
    public boolean isSkillAllowed(String skillId) {
        return skillId != null && ALLOWED_SKILLS.contains(skillId.toLowerCase(Locale.ROOT));
    }
    public String sanitizeText(String raw) {
        if (raw == null) return "";
        String cleaned = raw.replaceAll("[\\p{Cntrl}&&[^\\n\\t]]", "").trim();
        if (cleaned.length() > 400) cleaned = cleaned.substring(0, 400);
        if (DANGEROUS_PATTERN.matcher(cleaned).find()) return "Permintaan ditolak oleh penjaga keamanan AI.";
        return cleaned;
    }

    public static String matchBestIntent(String message, Map<String, List<String>> intentKeywords) {
        if (message == null || message.isBlank()) return "unknown";
        String normalized = message.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9\\s]", " ").replaceAll("\\s+", " ").trim();
        String[] tokens = normalized.split(" ");
        String bestIntent = "unknown"; double bestScore = 0.0;
        for (Map.Entry<String, List<String>> entry : intentKeywords.entrySet()) {
            double score = 0.0;
            for (String kwRaw : entry.getValue()) {
                String kw = kwRaw.toLowerCase(Locale.ROOT).trim();
                if (kw.contains(" ")) {
                    if (normalized.contains(kw)) score += 3.0;
                } else {
                    for (String t : tokens) {
                        if (t.equals(kw)) score += 2.2;
                        else if (t.length() >= 4 && kw.length() >= 4 && levenshtein(t, kw) == 1) score += 1.4;
                    }
                }
            }
            if (score > bestScore) { bestScore = score; bestIntent = entry.getKey(); }
        }
        return bestScore >= 1.4 ? bestIntent : "unknown";
    }

    private static int levenshtein(String a, String b) {
        int[] prev = new int[b.length() + 1], curr = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) prev[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            curr[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                curr[j] = Math.min(Math.min(curr[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost);
            }
            int[] tmp = prev; prev = curr; curr = tmp;
        }
        return prev[b.length()];
    }
}
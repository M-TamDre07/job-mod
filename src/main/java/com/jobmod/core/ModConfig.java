package com.jobmod.core;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;

/**
 * Konfigurasi server privat. Parameter kemunculan dibuat acak ketika instalasi pertama
 * dan disimpan di config.json; nilainya tidak pernah dikirim ke klien.
 */
public final class ModConfig {
    private static final SecureRandom SPAWN_RANDOM = new SecureRandom();

    public int overworldSingle = 42 + SPAWN_RANDOM.nextInt(28);
    public int wildernessPair = 5 + SPAWN_RANDOM.nextInt(11);
    public int campsitePair = 16 + SPAWN_RANDOM.nextInt(19);
    public int villagePair = 20 + SPAWN_RANDOM.nextInt(21);
    public int netherOverall = 8 + SPAWN_RANDOM.nextInt(18);
    public int endOverall = 2 + SPAWN_RANDOM.nextInt(10);
    public int netherEndPairShare = 15 + SPAWN_RANDOM.nextInt(31);
    public int spawnCooldownSeconds = 300 + SPAWN_RANDOM.nextInt(901);

    public boolean naturalSpawn = true;
    public int hireCostEmeralds = 1;
    public int hireDurationDays = 1;
    public int maxHireDays = 7;

    public boolean ollamaEnabled = false;
    public String ollamaUrl = "http://127.0.0.1:11434";
    public String ollamaModel = "llama3.2";
    public String llmProvider = "off";
    public String llmUrl = "";
    public String llmModel = "";
    public String personalityJob = "ramah";
    public String personalityTaska = "santai";
    public String customPromptJob = "";
    public String customPromptTaska = "";
    public boolean worldChanges = true;
    public boolean bridging = true;
    public boolean warnings = true;
    public boolean twinEnabled = false;
    public boolean cloudConsent = false;
    /** Public wiki retrieval is disabled by default and requires operator opt-in. */
    public boolean onlineKnowledgeEnabled = false;
    public boolean autoCamp = true;
    public List<Zone> protectedZones = new ArrayList<>();

    public record Zone(String dimension, int x, int y, int z, int radius) {
        public boolean contains(String dim, int px, int py, int pz) {
            return dimension.equals(dim) && Math.abs(px - x) <= radius && Math.abs(py - y) <= radius
                    && Math.abs(pz - z) <= radius;
        }
    }

    public boolean isProtected(String dim, int x, int y, int z) {
        return protectedZones.stream().anyMatch(zone -> zone.contains(dim, x, y, z));
    }

    public Personality personality(CharacterId id) {
        return Personality.parse(id == CharacterId.JOB ? personalityJob : personalityTaska);
    }

    public ModConfig clamp() {
        if (ollamaEnabled && "off".equals(llmProvider)) {
            llmProvider = "ollama";
            llmUrl = ollamaUrl;
            llmModel = ollamaModel;
        }
        ollamaEnabled = false;
        if (llmProvider == null) llmProvider = "off";
        if (protectedZones == null) protectedZones = new ArrayList<>();

        overworldSingle = pct(overworldSingle);
        int room = 100 - overworldSingle;
        wildernessPair = Math.min(pct(wildernessPair), room);
        campsitePair = Math.min(pct(campsitePair), room);
        villagePair = Math.min(pct(villagePair), room);
        netherOverall = pct(netherOverall);
        endOverall = pct(endOverall);
        netherEndPairShare = pct(netherEndPairShare);
        spawnCooldownSeconds = Math.max(30, Math.min(86400, spawnCooldownSeconds));

        hireCostEmeralds = Math.max(1, Math.min(64, hireCostEmeralds));
        hireDurationDays = Math.max(1, Math.min(7, hireDurationDays));
        maxHireDays = Math.max(hireDurationDays, Math.min(30, maxHireDays));
        return this;
    }

    /** Hanya opsi yang memang boleh diubah lewat GUI admin. Peluang spawn tidak diekspos. */
    public void adjust(String key, int delta) {
        int d = Math.max(-10, Math.min(10, delta));
        switch (key) {
            case "hirecost" -> hireCostEmeralds += d;
            case "hiredays" -> hireDurationDays += d;
            case "hiremax" -> maxHireDays += d;
            case "spawn" -> naturalSpawn = !naturalSpawn;
            case "llm" -> {
                LlmProtocol.Provider[] all = LlmProtocol.Provider.values();
                llmProvider = all[(LlmProtocol.Provider.parse(llmProvider).ordinal() + 1) % all.length]
                        .name().toLowerCase(java.util.Locale.ROOT);
                llmUrl = "";
                llmModel = "";
            }
            case "consent" -> cloudConsent = !cloudConsent;
            case "knowledge" -> onlineKnowledgeEnabled = !onlineKnowledgeEnabled;
            case "autocamp" -> autoCamp = !autoCamp;
            case "twins" -> twinEnabled = !twinEnabled;
            default -> { }
        }
        clamp();
    }

    private static int pct(int value) { return Math.max(0, Math.min(100, value)); }
}

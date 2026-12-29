package com.jobmod.core;

/** Konfigurasi server. Semua peluang dalam persen. */
public final class ModConfig {
    public int overworldSingle = 64;
    public int wildernessPair = 10;
    public int campsitePair = 25;
    public int villagePair = 32;
    public int netherOverall = 25;
    public int endOverall = 10;
    public int netherEndPairShare = 30;
    public int spawnCooldownSeconds = 600;
    public boolean naturalSpawn = true;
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
    public boolean autoCamp = true;
    public java.util.List<Zone> protectedZones = new java.util.ArrayList<>();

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
            llmProvider = "ollama"; llmUrl = ollamaUrl; llmModel = ollamaModel;
        }
        ollamaEnabled = false;
        if (llmProvider == null) llmProvider = "off";
        if (protectedZones == null) protectedZones = new java.util.ArrayList<>();
        overworldSingle = pct(overworldSingle);
        int room = 100 - overworldSingle;
        wildernessPair = Math.min(pct(wildernessPair), room);
        campsitePair = Math.min(pct(campsitePair), room);
        villagePair = Math.min(pct(villagePair), room);
        netherOverall = pct(netherOverall); endOverall = pct(endOverall); netherEndPairShare = pct(netherEndPairShare);
        spawnCooldownSeconds = Math.max(30, Math.min(86400, spawnCooldownSeconds));
        return this;
    }

    public void adjust(String key, int delta) {
        int d = Math.max(-60, Math.min(60, delta));
        switch (key) {
            case "single" -> overworldSingle += d;
            case "wild" -> wildernessPair += d;
            case "camp" -> campsitePair += d;
            case "village" -> villagePair += d;
            case "nether" -> netherOverall += d;
            case "end" -> endOverall += d;
            case "cooldown" -> spawnCooldownSeconds += d;
            case "spawn" -> naturalSpawn = !naturalSpawn;
            case "llm" -> {
                LlmProtocol.Provider[] all = LlmProtocol.Provider.values();
                llmProvider = all[(LlmProtocol.Provider.parse(llmProvider).ordinal() + 1) % all.length]
                        .name().toLowerCase(java.util.Locale.ROOT);
                llmUrl = ""; llmModel = "";
            }
            case "consent" -> cloudConsent = !cloudConsent;
            case "autocamp" -> autoCamp = !autoCamp;
            default -> { }
        }
        clamp();
    }
    private static int pct(int v) { return Math.max(0, Math.min(100, v)); }
}

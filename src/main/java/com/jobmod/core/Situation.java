package com.jobmod.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Potret keadaan sekitar; dipakai untuk peringatan, jawaban lokal, dan konteks LLM. */
public final class Situation {
    public record Seen(String name, int x, int y, int z, int distance, String direction) {}
    public record Alert(String key, String message) {}
    public String dimension = "overworld", biome = "?";
    public boolean night;
    public int light = 15;
    public List<Seen> threats = new ArrayList<>();
    public List<Seen> resources = new ArrayList<>();
    public boolean lavaNear;
    public boolean ownerNear;
    public float ownerHealth = 20, ownerMaxHealth = 20;
    public int ownerFood = 20, ownerAir = 300, ownerMaxAir = 300;
    public boolean ownerOnFire;
    public float health = 20, maxHealth = 20;
    public int food = 20;
    public String tool = "";
    public int toolDurabilityPercent = 100;
    public Map<String, Integer> inventory = Map.of();

    /** Arah mata angin Minecraft: utara = -Z, timur = +X. */
    public static String direction(double dx, double dz) {
        String[] names = {"utara", "timur laut", "timur", "tenggara", "selatan", "barat daya", "barat", "barat laut"};
        double angle = Math.toDegrees(Math.atan2(dx, -dz));
        return names[(int) Math.floorMod(Math.round(angle / 45), 8L)];
    }

    public List<Alert> alerts() {
        List<Alert> out = new ArrayList<>();
        if (ownerNear) {
            for (Seen t : threats) if (t.name().equals("creeper") && t.distance() <= 8) {
                out.add(new Alert("creeper", "Awas, creeper di " + t.direction() + ", " + t.distance() + " blok!"));
                break;
            }
            if (ownerHealth <= 6) out.add(new Alert("sekarat", "Darahmu tinggal sedikit! Mundur dan makan."));
            if (ownerAir < ownerMaxAir / 3) out.add(new Alert("tenggelam", "Cepat naik, napasmu hampir habis!"));
            if (ownerOnFire) out.add(new Alert("api", "Kamu terbakar!"));
            if (ownerFood <= 6) out.add(new Alert("lapar", "Kamu lapar, makan dulu."));
        }
        if (lavaNear) out.add(new Alert("lava", "Ada lava di dekat sini, hati-hati."));
        if (threats.size() >= 4) out.add(new Alert("banyak", "Banyak musuh di sekitar (" + threats.size() + ")."));
        if (!tool.isEmpty() && toolDurabilityPercent <= 10) out.add(new Alert("alat", "Alatku (" + tool + ") hampir patah."));
        return out;
    }

    public String describe() {
        StringBuilder s = new StringBuilder();
        s.append("Dimensi ").append(dimension).append(", bioma ").append(biome).append(night ? ", malam" : ", siang")
                .append(", cahaya ").append(light).append(". ");
        s.append(String.format("Darahku %.0f/%.0f, lapar %d/20. ", health, maxHealth, food));
        if (!tool.isEmpty()) s.append("Memegang ").append(tool).append(" (").append(toolDurabilityPercent).append("%). ");
        s.append("Ransel: ").append(inventory.isEmpty() ? "kosong" : inventory).append(". ");
        if (ownerNear) s.append(String.format("Pemain: darah %.0f/%.0f, lapar %d, napas %d%s. ", ownerHealth,
                ownerMaxHealth, ownerFood, ownerAir, ownerOnFire ? ", terbakar" : ""));
        for (Seen t : threats.stream().limit(6).toList()) s.append("Musuh ").append(t.name()).append(' ').append(t.distance()).append(" blok di ").append(t.direction()).append(". ");
        for (Seen r : resources.stream().limit(8).toList()) s.append("Terlihat ").append(r.name()).append(" di ").append(r.x()).append(' ').append(r.y()).append(' ').append(r.z()).append(". ");
        if (lavaNear) s.append("Ada lava dekat. ");
        return s.toString().trim();
    }
}
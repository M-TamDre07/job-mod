package com.jobmod.core;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Nama barang Indonesia/Inggris menjadi id vanilla (tanpa awalan minecraft:). */
public final class ItemNames {
    private static final Map<String, String> TOOLS = new LinkedHashMap<>();
    private static final Map<String, String> MATERIALS = new LinkedHashMap<>();
    private static final Map<String, String> ITEMS = new LinkedHashMap<>();
    private static final Map<String, String> ORES = new LinkedHashMap<>();

    static {
        put(TOOLS, "pickaxe", "pickaxe", "beliung");
        put(TOOLS, "axe", "axe", "kapak");
        put(TOOLS, "sword", "sword", "pedang");
        put(TOOLS, "shovel", "shovel", "sekop");
        put(TOOLS, "hoe", "hoe", "cangkul");
        put(MATERIALS, "wooden", "kayu", "wooden", "wood");
        put(MATERIALS, "stone", "batu", "stone");
        put(MATERIALS, "iron", "besi", "iron");
        put(MATERIALS, "golden", "emas", "golden", "gold");
        put(MATERIALS, "diamond", "berlian", "diamond");
        put(ITEMS, "crafting_table", "crafting table", "meja kerja", "meja crafting");
        put(ITEMS, "fishing_rod", "fishing rod", "alat pancing", "joran", "pancingan");
        put(ITEMS, "furnace", "furnace", "tungku");
        put(ITEMS, "shield", "shield", "perisai", "tameng");
        put(ITEMS, "bow", "bow", "busur");
        put(ITEMS, "arrow", "arrow", "anak panah", "panah");
        put(ITEMS, "torch", "torch", "obor");
        put(ITEMS, "chest", "chest", "peti");
        put(ITEMS, "bread", "bread", "roti");
        put(ITEMS, "stick", "stick", "tongkat");
        put(ITEMS, "oak_planks", "planks", "papan");
        put(ITEMS, "iron_ingot", "iron ingot", "batang besi", "ingot besi");
        put(ITEMS, "gold_ingot", "gold ingot", "batang emas", "ingot emas");
        put(ITEMS, "glass", "glass", "kaca");
        put(ITEMS, "charcoal", "charcoal", "arang");
        put(ORES, "diamond", "diamond", "berlian");
        put(ORES, "iron", "iron", "besi");
        put(ORES, "gold", "gold", "emas");
        put(ORES, "coal", "coal", "batubara", "batu bara");
        put(ORES, "copper", "copper", "tembaga");
        put(ORES, "redstone", "redstone");
        put(ORES, "lapis", "lapis");
        put(ORES, "emerald", "emerald", "zamrud");
        put(ORES, "quartz", "quartz", "kuarsa");
        put(ORES, "ancient_debris", "ancient debris", "netherite", "debris");
        put(ORES, "stone", "cobblestone", "batu");
    }

    private ItemNames() {}

    private static void put(Map<String, String> map, String id, String... names) {
        for (String name : names) map.put(name, id);
    }

    private static boolean has(String phrase, String word) {
        return (" " + phrase + " ").contains(" " + word + " ");
    }

    private static String match(String phrase, Map<String, String> map) {
        String best = null;
        int length = 0;
        for (var e : map.entrySet()) {
            if (e.getKey().length() > length && has(phrase, e.getKey())) {
                best = e.getValue();
                length = e.getKey().length();
            }
        }
        return best;
    }

    /** Barang untuk dibuat atau dilebur; null jika tidak dikenal. */
    public static String item(String phrase) {
        String tool = match(phrase, TOOLS);
        if (tool != null) {
            String material = match(phrase, MATERIALS);
            return (material == null ? "stone" : material) + "_" + tool;
        }
        String known = match(phrase, ITEMS);
        if (known != null) return known;
        for (String word : phrase.split(" ")) {
            if (word.matches("[a-z]+(_[a-z]+)+")) return word;
        }
        return null;
    }

    public static String ore(String phrase) { return match(phrase, ORES); }

    /** Id blok yang menghasilkan bahan tambang ini. */
    public static List<String> oreBlocks(String ore) {
        return switch (ore) {
            case "quartz" -> List.of("nether_quartz_ore");
            case "ancient_debris" -> List.of("ancient_debris");
            case "stone" -> List.of("stone", "deepslate", "cobblestone");
            case "gold" -> List.of("gold_ore", "deepslate_gold_ore", "nether_gold_ore");
            default -> List.of(ore + "_ore", "deepslate_" + ore + "_ore");
        };
    }
}
package com.jobmod.core;

import java.util.List;
import java.util.Set;

/** Pagar pengaman: hanya blok alami yang boleh digali, dan tidak di dekat bangunan atau lava. */
public final class Safety {
    private static final Set<String> NATURAL = Set.of("stone", "deepslate", "granite", "diorite", "andesite", "tuff",
            "calcite", "dripstone_block", "dirt", "coarse_dirt", "grass_block", "gravel", "sand", "red_sand",
            "sandstone", "netherrack", "basalt", "blackstone", "soul_sand", "soul_soil", "end_stone", "clay",
            "ancient_debris", "magma_block", "smooth_basalt");
    private static final Set<String> BUILT = Set.of("crafting_table", "furnace", "blast_furnace", "smoker", "bricks",
            "bookshelf", "lantern", "ladder", "barrel", "hopper", "anvil", "enchanting_table", "brewing_stand",
            "beacon", "campfire", "rail", "powered_rail", "redstone_wire", "composter");
    private static final List<String> BUILT_SUFFIX = List.of("_planks", "_door", "_trapdoor", "_bed", "chest",
            "_glass", "glass", "glass_pane", "_stairs", "_slab", "_wool", "_fence", "_fence_gate", "_sign",
            "shulker_box", "_bricks", "_concrete", "_terracotta_tiles", "_carpet", "_button", "_pressure_plate");
    private static final Set<String> VALUABLE = Set.of("diamond", "emerald", "netherite_ingot", "netherite_scrap",
            "ancient_debris", "diamond_block", "emerald_block", "netherite_block", "totem_of_undying", "elytra",
            "nether_star", "enchanted_golden_apple", "enchanted_book", "shulker_box");
    private Safety() {}
    public static boolean natural(String block) { return NATURAL.contains(block) || block.endsWith("_ore"); }
    public static boolean builtByPlayer(String block) { return BUILT.contains(block) || BUILT_SUFFIX.stream().anyMatch(block::endsWith); }
    public static boolean valuable(String item) { return VALUABLE.contains(item) || item.startsWith("diamond_") || item.startsWith("netherite_"); }
    public static String breakRefusal(String block, Iterable<String> nearby, Iterable<String> adjacent) {
        if (!natural(block)) return "itu bukan blok alami";
        for (String a : adjacent) if (a.equals("lava")) return "ada lava di baliknya";
        for (String n : nearby) if (builtByPlayer(n)) return "terlalu dekat dengan bangunan";
        return null;
    }
}
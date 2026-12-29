package com.jobmod.mod;

import com.jobmod.core.CraftPlanner;
import net.minecraft.block.BlockState;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.recipe.Ingredient;
import net.minecraft.recipe.Recipe;
import net.minecraft.recipe.RecipeType;
import net.minecraft.registry.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Identifier;
import java.util.*;

/** Resep asli dari server, diubah ke bentuk yang dipahami CraftPlanner. */
final class Workshop {
    private static final Set<String> RAW = Set.of("cobblestone", "cobbled_deepslate", "raw_iron", "raw_gold",
            "raw_copper", "coal", "diamond", "redstone", "lapis_lazuli", "emerald", "quartz");
    private static MinecraftServer cachedFor;
    private static Map<String, List<CraftPlanner.Recipe>> cached;
    private Workshop() {}
    static void reset() { cachedFor = null; cached = null; }
    static CraftPlanner planner(MinecraftServer server, Set<String> logs) {
        if (cached == null || cachedFor != server) {
            Map<String, List<CraftPlanner.Recipe>> all = new HashMap<>();
            for (var r : server.getRecipeManager().listAllOfType(RecipeType.CRAFTING)) add(server, all, r, false);
            for (var r : server.getRecipeManager().listAllOfType(RecipeType.SMELTING)) add(server, all, r, true);
            cachedFor = server; cached = all;
        }
        return new CraftPlanner(cached, id -> RAW.contains(id)
                || (id.endsWith("_log") && !id.startsWith("stripped") && (logs.isEmpty() || logs.contains(id))));
    }
    static Set<String> logsNearby(ServerWorld world, BlockPos center) {
        Set<String> found = new HashSet<>();
        for (BlockPos pos : BlockPos.iterate(center.add(-16, -4, -16), center.add(16, 8, 16))) {
            BlockState state = world.getBlockState(pos);
            if (state.isIn(BlockTags.LOGS)) found.add(Work.id(state));
        }
        return found;
    }
    private static void add(MinecraftServer server, Map<String, List<CraftPlanner.Recipe>> all, Recipe<?> r, boolean smelt) {
        ItemStack out = r.getOutput(server.getRegistryManager());
        if (out.isEmpty() || r.isIgnoredInRecipeBook()) return;
        Identifier id = Registries.ITEM.getId(out.getItem());
        if (!id.getNamespace().equals("minecraft")) return;
        List<List<String>> slots = new ArrayList<>();
        for (Ingredient ingredient : r.getIngredients()) {
            if (ingredient.isEmpty()) continue;
            List<String> options = Arrays.stream(ingredient.getMatchingStacks())
                    .map(s -> Registries.ITEM.getId(s.getItem()).getPath()).toList();
            if (options.isEmpty()) return;
            slots.add(options);
        }
        if (slots.isEmpty()) return;
        all.computeIfAbsent(id.getPath(), k -> new ArrayList<>()).add(
                new CraftPlanner.Recipe(id.getPath(), out.getCount(), slots, !smelt && !r.fits(2, 2), smelt));
    }
}
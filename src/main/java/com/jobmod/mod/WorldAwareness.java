package com.jobmod.mod;

import com.jobmod.core.MinecraftEntityKnowledge;
import net.minecraft.block.BlockState;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Non-invasive social awareness: observe, look at, and politely acknowledge nearby mobs.
 * It never changes another mob's goals, inventory, ownership, target, or trade state.
 */
final class WorldAwareness {
    private WorldAwareness() {}

    static void tick(CompanionEntity companion, ServerWorld world) {
        if (companion.age % 40 != 0 || !companion.hasActiveHire() || companion.inCombat()
                || companion.hasTasks() || companion.owner() == null) return;
        PlayerEntity owner = world.getPlayerByUuid(companion.owner());
        if (owner == null || companion.squaredDistanceTo(owner) > 24 * 24) return;

        List<MobEntity> nearby = world.getEntitiesByClass(MobEntity.class,
                companion.getBoundingBox().expand(8.0),
                mob -> mob != companion && mob.isAlive());
        nearby.sort(Comparator.comparingDouble(companion::squaredDistanceTo));

        MobEntity fallback = null;
        MobEntity socialTarget = null;
        MinecraftEntityKnowledge.Profile socialProfile = null;
        for (MobEntity mob : nearby) {
            String id = Registries.ENTITY_TYPE.getId(mob.getType()).toString();
            MinecraftEntityKnowledge.Profile profile = MinecraftEntityKnowledge.find(id).orElse(null);
            if (profile == null) continue;
            if (fallback == null) fallback = mob;
            if ("greet".equals(profile.socialPolicy) || "respect".equals(profile.socialPolicy)) {
                socialTarget = mob;
                socialProfile = profile;
                break;
            }
        }

        // Prefer village/trader interactions over a closer pet or farm animal.
        if (socialTarget == null) {
            if (fallback != null) companion.getLookControl().lookAt(fallback, 25.0f, 25.0f);
            return;
        }

        companion.getLookControl().lookAt(socialTarget, 25.0f, 25.0f);
        String id = Registries.ENTITY_TYPE.getId(socialTarget.getType()).toString();
        if (!companion.markSocialNotice(id, world.getTime(), 1200)) return;
        companion.wave();
        if ("respect".equals(socialProfile.socialPolicy)) {
            companion.say("Golem besi sedang menjaga desa. Aku akan memberi ruang dan tidak menghalangi jalurnya.");
        } else if ("greet".equals(socialProfile.socialPolicy)) {
            String name = socialTarget.getDisplayName().getString().replaceAll("[\\p{Cntrl}]", "").trim();
            if (name.length() > 48) name = name.substring(0, 48);
            companion.say("Halo, " + (name.isEmpty() ? "kawan" : name)
                    + ". Kita bisa berinteraksi dengan sopan; transaksi tetap menunggu perintahmu.");
        }
    }

    /**
     * Concise nearby context for the AI. Unknown modded entities, blocks, and
     * inventory items are identified by runtime registry ID; optional adapters
     * add descriptions without granting permission to mutate game state.
     */
    static String describeNearby(CompanionEntity companion) {
        List<String> context = new ArrayList<>();
        List<MobEntity> nearby = companion.getWorld().getEntitiesByClass(MobEntity.class,
                companion.getBoundingBox().expand(10.0),
                mob -> mob != companion && mob.isAlive());
        nearby.sort(Comparator.comparingDouble(companion::squaredDistanceTo));

        List<String> entities = new ArrayList<>();
        for (MobEntity mob : nearby.stream().limit(6).toList()) {
            String id = Registries.ENTITY_TYPE.getId(mob.getType()).toString();
            String display = mob.getDisplayName().getString().replaceAll("[\\p{Cntrl}]", "").trim();
            if (display.length() > 48) display = display.substring(0, 48);
            Optional<MinecraftEntityKnowledge.Profile> profile = MinecraftEntityKnowledge.find(id);
            if (profile.isPresent()) {
                entities.add(display + " [" + id + "]: " + profile.get().summary);
            } else {
                Optional<String> modInfo = ModCompatibility.describeEntity(mob);
                entities.add(display + " [" + id + "]" + modInfo.map(value -> ": " + value)
                        .orElse(": entitas terdaftar dari game/mod lain; amati tanpa mengubah perilakunya."));
            }
        }
        if (!entities.isEmpty()) context.add("Entitas di sekitar: " + String.join(" | ", entities));

        String items = describeModdedInventory(companion);
        if (!items.isEmpty()) context.add(items);

        String blocks = describeModdedBlocks(companion);
        if (!blocks.isEmpty()) context.add(blocks);

        return String.join("\\n", context);
    }

    private static String describeModdedInventory(CompanionEntity companion) {
        Map<String, String> items = new LinkedHashMap<>();
        for (int i = 0; i < companion.backpack().size() && items.size() < 4; i++) {
            ItemStack stack = companion.backpack().getStack(i);
            if (stack.isEmpty()) continue;
            Identifier id = Registries.ITEM.getId(stack.getItem());
            if ("minecraft".equals(id.getNamespace()) || items.containsKey(id.toString())) continue;
            String description = ModCompatibility.describeItem(stack).orElse(
                    "item dari mod lain; identifikasi dari ID registry dan jangan gunakan atau konsumsi tanpa perintah pemain.");
            items.put(id.toString(), stack.getCount() + "x " + id + ": " + description);
        }
        return items.isEmpty() ? "" : "Item modded di ransel Job: " + String.join(" | ", items.values());
    }

    private static String describeModdedBlocks(CompanionEntity companion) {
        ServerWorld world = (ServerWorld) companion.getWorld();
        BlockPos center = companion.getBlockPos();
        Map<String, String> blocks = new LinkedHashMap<>();

        // Small bounded scan. Check chunk-loaded state first so context gathering
        // never forces a neighboring chunk to load.
        for (int y = -1; y <= 2 && blocks.size() < 4; y++) {
            for (int x = -4; x <= 4 && blocks.size() < 4; x++) {
                for (int z = -4; z <= 4 && blocks.size() < 4; z++) {
                    int blockX = center.getX() + x;
                    int blockY = center.getY() + y;
                    int blockZ = center.getZ() + z;
                    if (!world.isChunkLoaded(blockX >> 4, blockZ >> 4)) continue;
                    BlockPos pos = new BlockPos(blockX, blockY, blockZ);
                    BlockState state = world.getBlockState(pos);
                    if (state.isAir()) continue;
                    Identifier id = Registries.BLOCK.getId(state.getBlock());
                    if ("minecraft".equals(id.getNamespace()) || blocks.containsKey(id.toString())) continue;

                    String description = ModCompatibility.describeBlock(state, world, pos).orElse(
                            "blok dari mod lain; amati berdasarkan ID registry tanpa menempatkan, memecahkan, atau mengaktifkannya.");
                    blocks.put(id.toString(), id + ": " + description);
                }
            }
        }
        return blocks.isEmpty() ? "" : "Blok modded di sekitar: " + String.join(" | ", blocks.values());
    }

    /** Local factual answer only when the current game registry actually contains the entity. */
    static Optional<String> answer(String question) {
        MinecraftEntityKnowledge.Profile profile = MinecraftEntityKnowledge.matchQuestion(question).orElse(null);
        if (profile == null) return Optional.empty();
        try {
            Identifier id = new Identifier(profile.id);
            if (Registries.ENTITY_TYPE.getOrEmpty(id).isEmpty()) return Optional.empty();
            return Optional.of(profile.summary);
        } catch (RuntimeException ignored) {
            return Optional.empty();
        }
    }
}

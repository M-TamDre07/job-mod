package com.jobmod.mod;

import com.jobmod.core.MinecraftEntityKnowledge;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.registry.Registries;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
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

    /** Concise nearby-entity context passed to the AI; dynamic registry IDs support unknown modded mobs. */
    static String describeNearby(CompanionEntity companion) {
        List<MobEntity> nearby = companion.getWorld().getEntitiesByClass(MobEntity.class,
                companion.getBoundingBox().expand(10.0),
                mob -> mob != companion && mob.isAlive());
        nearby.sort(Comparator.comparingDouble(companion::squaredDistanceTo));
        List<String> lines = new ArrayList<>();
        for (MobEntity mob : nearby.stream().limit(6).toList()) {
            String id = Registries.ENTITY_TYPE.getId(mob.getType()).toString();
            String display = mob.getDisplayName().getString();
            Optional<MinecraftEntityKnowledge.Profile> profile = MinecraftEntityKnowledge.find(id);
            if (profile.isPresent()) {
                lines.add(display + " [" + id + "]: " + profile.get().summary);
            } else {
                Optional<String> modInfo = ModCompatibility.describeEntity(mob);
                lines.add(display + " [" + id + "]" + modInfo.map(value -> ": " + value)
                        .orElse(": entitas terdaftar dari game/mod lain; amati tanpa mengubah perilakunya."));
            }
        }
        return lines.isEmpty() ? "" : "Entitas di sekitar: " + String.join(" | ", lines);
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

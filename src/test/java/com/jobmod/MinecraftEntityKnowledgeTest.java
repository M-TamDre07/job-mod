package com.jobmod;

import com.jobmod.core.MinecraftEntityKnowledge;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MinecraftEntityKnowledgeTest {
    @Test
    void loadsVersionedAssetCatalog() {
        assertEquals("26.4.1", MinecraftEntityKnowledge.datasetVersion());
        assertTrue(MinecraftEntityKnowledge.size() >= 35);
    }

    @Test
    void catalogIncludesVillagerAndIronGolemMetadata() {
        var villager = MinecraftEntityKnowledge.find("minecraft:villager").orElseThrow();
        assertEquals("villager", villager.textureGroup);
        assertEquals("greet", villager.socialPolicy);
        assertTrue(villager.summary.contains("berdagang"));

        var golem = MinecraftEntityKnowledge.find("minecraft:iron_golem").orElseThrow();
        assertEquals("iron_golem", golem.textureGroup);
        assertEquals("respect", golem.socialPolicy);
        assertTrue(golem.summary.contains("pelindung desa"));
    }

    @Test
    void keywordMatchingFindsIndonesianAndEnglishMobNames() {
        assertEquals("minecraft:villager",
                MinecraftEntityKnowledge.matchQuestion("bagaimana cara berdagang dengan villager?")
                        .orElseThrow().id);
        assertEquals("minecraft:iron_golem",
                MinecraftEntityKnowledge.matchQuestion("apa fungsi golem besi?")
                        .orElseThrow().id);
        assertEquals("minecraft:villager",
                MinecraftEntityKnowledge.matchQuestion("VILLAGER")
                        .orElseThrow().id);
    }

    @Test
    void datasetIncludesAdditionalPassiveAndAquaticProfiles() {
        var armadillo = MinecraftEntityKnowledge.find("minecraft:armadillo").orElseThrow();
        assertEquals("armadillo", armadillo.textureGroup);
        assertEquals("entity.minecraft.armadillo", armadillo.translationKey);

        var mooshroom = MinecraftEntityKnowledge.find("minecraft:mooshroom").orElseThrow();
        assertEquals("cow", mooshroom.textureGroup);

        var nautilus = MinecraftEntityKnowledge.find("minecraft:nautilus").orElseThrow();
        assertEquals("nautilus", nautilus.textureGroup);

        assertTrue(MinecraftEntityKnowledge.find("minecraft:glow_squid").isPresent());
        assertTrue(MinecraftEntityKnowledge.find("minecraft:tadpole").isPresent());
    }

    @Test
    void keywordMatchingFindsNewIndonesianAndEnglishEntityNames() {
        assertEquals("minecraft:armadillo",
                MinecraftEntityKnowledge.matchQuestion("armadilo itu hewan apa?").orElseThrow().id);
        assertEquals("minecraft:nautilus",
                MinecraftEntityKnowledge.matchQuestion("apa itu nautilus?").orElseThrow().id);
        assertEquals("minecraft:mooshroom",
                MinecraftEntityKnowledge.matchQuestion("jelaskan sapi jamur").orElseThrow().id);
    }

    @Test
    void datasetRecordsAssetAndGameplayReferenceSources() {
        var source = MinecraftEntityKnowledge.datasetSource();
        assertTrue(source.paths.contains("assets/minecraft/lang/id_id.json"));
        assertTrue(source.paths.contains("assets/minecraft/lang/en_us.json"));
        assertTrue(source.gameplayReferences.size() >= 10);
    }

    @Test
    void datasetPointsToRequestedAssetRepositoryAndRef() {
        var villager = MinecraftEntityKnowledge.find("minecraft:villager").orElseThrow();
        assertEquals("villager", villager.textureGroup);
        assertEquals("entity.minecraft.villager", villager.translationKey);
    }
}

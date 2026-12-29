package com.jobmod;

import com.jobmod.core.MinecraftEntityKnowledge;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MinecraftEntityKnowledgeTest {
    @Test
    void loadsVersionedAssetCatalog() {
        assertEquals("26.4.1", MinecraftEntityKnowledge.datasetVersion());
        assertTrue(MinecraftEntityKnowledge.size() >= 20);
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
    void datasetPointsToRequestedAssetRepositoryAndRef() {
        var villager = MinecraftEntityKnowledge.find("minecraft:villager").orElseThrow();
        assertEquals("villager", villager.textureGroup);
        assertEquals("entity.minecraft.villager", villager.translationKey);
    }
}

package com.jobmod;

import com.jobmod.core.BlockKnowledge;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BlockKnowledgeTest {
    private BlockKnowledge.Facts facts(
            boolean ore, boolean log, boolean terrain, boolean blockEntity,
            boolean protectedArea, boolean lava, boolean hasTool, double distance, double hardness
    ) {
        return new BlockKnowledge.Facts(
                "examplemod:sample_block", false, false, ore, log, terrain, false,
                blockEntity, false, false, protectedArea, lava, false, hasTool, true,
                hardness, distance, distance, true
        );
    }

    @Test
    void unknownModdedBlockFailsClosed() {
        var result = BlockKnowledge.assess(facts(false, false, false, false, false, false, true, 2, 1));
        assertEquals(BlockKnowledge.Category.UNKNOWN, result.category());
        assertFalse(result.safeToHarvest());
    }

    @Test
    void taggedModdedOreCanBeRecognizedWithoutHardcodedRegistryName() {
        var result = BlockKnowledge.assess(facts(true, false, false, false, false, false, true, 3, 3));
        assertEquals(BlockKnowledge.Category.ORE, result.category());
        assertTrue(result.safeToHarvest());
    }

    @Test
    void containersAndMachinesAreNeverHarvestTargets() {
        var result = BlockKnowledge.assess(facts(true, false, false, true, false, false, true, 1, 2));
        assertEquals(BlockKnowledge.Category.BLOCK_ENTITY, result.category());
        assertFalse(result.safeToHarvest());
    }

    @Test
    void protectedAreasAndNearbyHazardsAreRejected() {
        assertFalse(BlockKnowledge.assess(facts(true, false, false, false, true, false, true, 1, 2)).safeToHarvest());
        assertFalse(BlockKnowledge.assess(facts(true, false, false, false, false, true, true, 1, 2)).safeToHarvest());
    }

    @Test
    void saferCloserCandidateGetsHigherPriority() {
        var close = BlockKnowledge.assess(facts(true, false, false, false, false, false, true, 2, 2));
        var far = BlockKnowledge.assess(facts(true, false, false, false, false, false, false, 8, 5));
        assertTrue(close.priority() > far.priority());
    }

    @Test
    void matureReplaceableCropCanBeHarvestedWhenItIsTaggedAndSafe() {
        var crop = new BlockKnowledge.Facts(
                "minecraft:wheat", false, false, false, false, false, true,
                false, true, false, false, false, false, true, false,
                0.0, 2.0, 2.0, true
        );
        var result = BlockKnowledge.assess(crop);
        assertEquals(BlockKnowledge.Category.MATURE_CROP, result.category());
        assertTrue(result.safeToHarvest());
    }

    @Test
    void unavailablePathIsRejected() {
        var f = facts(true, false, false, false, false, false, true, 3, 2);
        var noPath = new BlockKnowledge.Facts(f.registryId(), f.air(), f.fluid(), f.oreTag(),
                f.naturalLog(), f.naturalTerrain(), f.matureCrop(), f.hasBlockEntity(), f.replaceable(),
                f.unbreakable(), f.protectedArea(), f.nearHazard(), f.nearPlayerStructure(),
                f.hasSuitableTool(), f.toolRequired(), f.hardness(), f.distance(), f.routeCost(), false);
        assertFalse(BlockKnowledge.assess(noPath).safeToHarvest());
    }
}

package com.jobmod.api.compat;

import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.Optional;

/**
 * Optional, read-only integration SPI for other Fabric mods.
 *
 * A provider describes content owned by its own mod so Job Mod can add it to
 * the language model's retrieval context. Providers must not mutate game state,
 * inventories, entity goals, ownership, targets, or trades.
 */
public interface CompatProvider {
    /** Namespace/mod id this provider handles, for example "examplemod". */
    String modId();

    /** Optional short, plain-text context for an entity; return empty when unsupported. */
    default Optional<String> describeEntity(Entity entity) {
        return Optional.empty();
    }

    /** Optional short, plain-text context for an item stack owned by this mod. */
    default Optional<String> describeItem(ItemStack stack) {
        return Optional.empty();
    }

    /** Optional short, plain-text context for a block owned by this mod. */
    default Optional<String> describeBlock(BlockState state, World world, BlockPos pos) {
        return Optional.empty();
    }
}

package com.jobmod.mod;

import com.jobmod.core.Safety;
import com.jobmod.core.BlockKnowledge;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.CropBlock;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Box;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameRules;
import java.util.ArrayList;
import java.util.List;

/** Semua perubahan blok lewat sini supaya pagar pengaman berlaku. */
final class Work {
    private Work() {}
    static String id(BlockState state) { return Registries.BLOCK.getId(state.getBlock()).getPath(); }
    static boolean mayChange(CompanionEntity c, ServerWorld world, BlockPos pos) {
        return Services.config().worldChanges && world.getGameRules().getBoolean(GameRules.DO_MOB_GRIEFING)
                && !Services.config().isProtected(world.getRegistryKey().getValue().getPath(), pos.getX(), pos.getY(), pos.getZ());
    }
    static String refusal(CompanionEntity c, ServerWorld world, BlockPos pos) {
        BlockKnowledge.Assessment assessment = assess(c, world, pos);
        if (!assessment.safeToHarvest()) return assessment.reason();
        if (builtNearby(world, pos, 3)) return "terlalu dekat dengan bangunan pemain";
        return null;
    }

    /**
     * Inspect live block-state properties and registry tags. Only the small core
     * facts are used for the action decision; unknown modded blocks fail closed.
     */
    static BlockKnowledge.Assessment assess(CompanionEntity c, ServerWorld world, BlockPos pos) {
        BlockState state = world.getBlockState(pos);
        String registryId = Registries.BLOCK.getId(state.getBlock()).toString();
        String path = id(state);
        boolean ore = isOreTag(state);
        boolean log = state.isIn(BlockTags.LOGS) && naturalTree(world, pos);
        boolean terrain = Safety.natural(path) && !state.isIn(BlockTags.LOGS);
        boolean crop = state.getBlock() instanceof CropBlock cropBlock && cropBlock.isMature(state);
        boolean lavaNear = false;
        for (Direction direction : Direction.values()) {
            if (world.getFluidState(pos.offset(direction)).isIn(FluidTags.LAVA)) {
                lavaNear = true;
                break;
            }
        }
        boolean toolRequired = state.isToolRequired();
        boolean suitableTool = !toolRequired || c.bestTool(state).isSuitableFor(state);
        double distance = c.getPos().distanceTo(Vec3d.ofCenter(pos));
        float hardness = state.getHardness(world, pos);
        BlockKnowledge.Facts facts = new BlockKnowledge.Facts(
                registryId,
                state.isAir(),
                !world.getFluidState(pos).isEmpty(),
                ore,
                log,
                terrain,
                crop,
                state.hasBlockEntity(),
                state.isReplaceable(),
                hardness < 0,
                !mayChange(c, world, pos),
                lavaNear,
                false,
                suitableTool,
                toolRequired,
                hardness,
                distance,
                distance,
                true
        );
        return BlockKnowledge.assess(facts);
    }

    static boolean isOreTag(BlockState state) {
        return state.isIn(BlockTags.COAL_ORES)
                || state.isIn(BlockTags.COPPER_ORES)
                || state.isIn(BlockTags.DIAMOND_ORES)
                || state.isIn(BlockTags.EMERALD_ORES)
                || state.isIn(BlockTags.GOLD_ORES)
                || state.isIn(BlockTags.IRON_ORES)
                || state.isIn(BlockTags.LAPIS_ORES)
                || state.isIn(BlockTags.REDSTONE_ORES);
    }

    static boolean matchesOre(BlockState state, String ore) {
        return switch (ore) {
            case "coal" -> state.isIn(BlockTags.COAL_ORES);
            case "copper" -> state.isIn(BlockTags.COPPER_ORES);
            case "diamond" -> state.isIn(BlockTags.DIAMOND_ORES);
            case "emerald" -> state.isIn(BlockTags.EMERALD_ORES);
            case "gold" -> state.isIn(BlockTags.GOLD_ORES);
            case "iron" -> state.isIn(BlockTags.IRON_ORES);
            case "lapis" -> state.isIn(BlockTags.LAPIS_ORES);
            case "redstone" -> state.isIn(BlockTags.REDSTONE_ORES);
            case "ancient_debris" -> "ancient_debris".equals(id(state));
            case "quartz" -> id(state).endsWith("quartz_ore");
            default -> false;
        };
    }
    static boolean builtNearby(ServerWorld world, BlockPos center, int radius) {
        for (BlockPos p : BlockPos.iterate(center.add(-radius, -2, -radius), center.add(radius, 3, radius)))
            if (Safety.builtByPlayer(id(world.getBlockState(p)))) return true;
        return false;
    }
    static boolean naturalTree(ServerWorld world, BlockPos log) {
        for (BlockPos pos : BlockPos.iterate(log.add(-2, 0, -2), log.add(2, 8, 2))) {
            BlockState state = world.getBlockState(pos);
            if (state.isIn(BlockTags.LEAVES) && state.contains(net.minecraft.block.LeavesBlock.PERSISTENT)
                    && !state.get(net.minecraft.block.LeavesBlock.PERSISTENT)) return true;
        }
        return false;
    }
    static int breakTicks(CompanionEntity c, ServerWorld world, BlockPos pos) {
        BlockState state = world.getBlockState(pos);
        ItemStack tool = c.bestTool(state);
        float speed = Math.max(1.0f, tool.getMiningSpeedMultiplier(state));
        return Math.max(6, Math.min(200, (int) (state.getHardness(world, pos) * 30 / speed)));
    }
    static void breakBlock(CompanionEntity c, ServerWorld world, BlockPos pos) {
        if (c.freeSlots() == 0) throw new TaskFailed("Ransel penuh");
        BlockState state = world.getBlockState(pos);
        ItemStack tool = c.bestTool(state);
        boolean harvest = !state.isToolRequired() || tool.isSuitableFor(state);
        List<ItemStack> drops = harvest ? Block.getDroppedStacks(state, world, pos, world.getBlockEntity(pos), c, tool) : List.of();
        c.hold(tool);
        world.breakBlock(pos, false, c);
        drops.stream().filter(s -> !s.isEmpty()).forEach(c::store);
        c.wearOut(tool); c.exhaust(0.1f);
    }
    static boolean place(CompanionEntity c, ServerWorld world, BlockPos pos, BlockState state, Item item) {
        if (!mayChange(c, world, pos) || !world.getBlockState(pos).isReplaceable() || !state.canPlaceAt(world, pos)) return false;
        if (!state.getCollisionShape(world, pos).isEmpty() && !world.getEntitiesByClass(LivingEntity.class,
                new Box(pos), e -> e.isAlive()).isEmpty()) return false;
        if (c.take(item, 1) < 1) return false;
        world.setBlockState(pos, state);
        return true;
    }
}
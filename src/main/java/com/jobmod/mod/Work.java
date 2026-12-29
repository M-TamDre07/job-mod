package com.jobmod.mod;

import com.jobmod.core.Safety;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Box;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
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
        if (!mayChange(c, world, pos)) return "area ini tidak boleh diubah";
        BlockState state = world.getBlockState(pos);
        if (state.isIn(BlockTags.LOGS)) return naturalTree(world, pos) ? null : "itu kayu bangunan";
        List<String> adjacent = new ArrayList<>();
        for (Direction d : Direction.values()) adjacent.add(id(world.getBlockState(pos.offset(d))));
        List<String> nearby = new ArrayList<>();
        for (BlockPos p : BlockPos.iterate(pos.add(-3, -3, -3), pos.add(3, 3, 3))) nearby.add(id(world.getBlockState(p)));
        return Safety.breakRefusal(id(state), nearby, adjacent);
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
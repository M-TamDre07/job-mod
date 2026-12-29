package com.jobmod.mod;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import java.util.List;

/** Berjalan ke tujuan. Bila macet: panjat tangga, jembatani jurang, atau gali jalan yang aman. */
final class Travel {
    private static final List<Item> BRIDGE = List.of(Items.COBBLESTONE, Items.COBBLED_DEEPSLATE, Items.DIRT, Items.NETHERRACK);
    private BlockPos goal, ladder;
    private double best;
    private int ticks, stuck;

    boolean reach(CompanionEntity c, ServerWorld world, BlockPos target, double reach, boolean mayDig) {
        if (!target.equals(goal)) { goal = target.toImmutable(); ladder = null; best = Double.MAX_VALUE; ticks = stuck = 0; }
        double dx = target.getX() + 0.5 - c.getX(), dz = target.getZ() + 0.5 - c.getZ(), dy = target.getY() - c.getY();
        if (dx * dx + dz * dz <= reach * reach && dy >= -3 && dy <= 5) {
            c.getNavigation().stop(); goal = null; return true;
        }
        double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (distance < best - 0.5) { best = distance; stuck = 0; } else stuck++;
        if (++ticks > 20 * 180 || stuck > 300)
            throw new TaskFailed("Aku tidak bisa mencapai " + target.getX() + " " + target.getY() + " " + target.getZ());
        if (c.isClimbing() && dy > 0.5) {
            Vec3d v = c.getVelocity(); c.setVelocity(v.x, 0.2, v.z);
        }
        if (Math.abs(dy) > 2.5 && (ladder != null || (stuck > 20 && stuck % 20 == 1))) {
            if (ladder == null) ladder = BlockPos.findClosest(c.getBlockPos(), 6, 2,
                    p -> world.getBlockState(p).isIn(BlockTags.CLIMBABLE)).map(BlockPos::toImmutable).orElse(null);
            if (ladder != null) { climb(c, world, dy); return false; }
        }
        if (stuck > 40 && stuck % 15 == 0) {
            if (!bridge(c, world, dx, dy, dz) && mayDig) dig(c, world, dx, dy, dz);
        } else if (ticks % 10 == 1) {
            double step = Math.min(1.0, 24 / Math.max(1.0, distance));
            c.getNavigation().startMovingTo(c.getX() + dx * step, c.getY() + dy * step, c.getZ() + dz * step, 1.15);
        }
        return false;
    }
    private void climb(CompanionEntity c, ServerWorld world, double dy) {
        double lx = ladder.getX() + 0.5 - c.getX(), lz = ladder.getZ() + 0.5 - c.getZ();
        if (lx * lx + lz * lz > 0.5) c.getMoveControl().moveTo(ladder.getX() + 0.5, c.getY(), ladder.getZ() + 0.5, 0.9);
        else { c.setVelocity(lx * 0.2, dy > 0 ? 0.22 : -0.15, lz * 0.2); stuck = Math.max(0, stuck - 1); }
        BlockPos at = c.getBlockPos();
        boolean offTop = !world.getBlockState(at).isIn(BlockTags.CLIMBABLE) && lx * lx + lz * lz <= 0.5;
        if (offTop && stuck > 0) { c.setVelocity(c.getVelocity().add(0, 0.2, 0)); ladder = null; }
    }
    private static Direction towards(double dx, double dz) {
        if (Math.abs(dx) > Math.abs(dz)) return dx > 0 ? Direction.EAST : Direction.WEST;
        return dz > 0 ? Direction.SOUTH : Direction.NORTH;
    }
    private static boolean bridge(CompanionEntity c, ServerWorld world, double dx, double dy, double dz) {
        if (!Services.config().bridging || dy > 1.5) return false;
        BlockPos floor = c.getBlockPos().offset(towards(dx, dz)).down();
        BlockState state = world.getBlockState(floor);
        if (!state.isReplaceable() || !world.getBlockState(floor.down()).isReplaceable()) return false;
        for (Item item : BRIDGE) {
            if (!c.has(item)) continue;
            if (!Work.place(c, world, floor, blockFor(item), item)) return false;
            c.getMoveControl().moveTo(floor.getX() + 0.5, floor.getY() + 1, floor.getZ() + 0.5, 0.8);
            return true;
        }
        return false;
    }
    private static BlockState blockFor(Item item) {
        return item == Items.DIRT ? Blocks.DIRT.getDefaultState()
                : item == Items.NETHERRACK ? Blocks.NETHERRACK.getDefaultState()
                : item == Items.COBBLED_DEEPSLATE ? Blocks.COBBLED_DEEPSLATE.getDefaultState()
                : Blocks.COBBLESTONE.getDefaultState();
    }
    private static void dig(CompanionEntity c, ServerWorld world, double dx, double dy, double dz) {
        BlockPos ahead = c.getBlockPos().offset(towards(dx, dz));
        List<BlockPos> wanted = dy < -1.5 ? List.of(ahead.up(), ahead, ahead.down())
                : dy > 1.5 ? List.of(c.getBlockPos().up(2), ahead.up(2), ahead.up()) : List.of(ahead.up(), ahead);
        for (BlockPos pos : wanted) {
            if (!world.getBlockState(pos).getCollisionShape(world, pos).isEmpty()) {
                if (Work.refusal(c, world, pos) == null) Work.breakBlock(c, world, pos);
                return;
            }
        }
        c.getMoveControl().moveTo(ahead.getX() + 0.5, ahead.getY(), ahead.getZ() + 0.5, 1.0);
    }
}
package com.jobmod.mod;

import net.minecraft.block.Block;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;

/** Membongkar hanya blok yang dulu dipasang sendiri dan belum diganti siapa pun. */
final class PackTask implements Task {
    private final Travel travel = new Travel();
    private int delay;
    @Override public String describe() { return "membongkar kemah"; }
    @Override public NbtCompound save() { return Task.data("pack"); }

    @Override
    public boolean tick(CompanionEntity c, ServerWorld world) {
        if (!c.hasCamp()) throw new TaskFailed("Aku tidak punya kemah");
        if (!travel.reach(c, world, c.camp().add(0, 0, -3), 4, false)) return false;
        if (--delay > 0) return false;
        delay = 4;
        CompanionEntity.Placed last = c.lastPlaced();
        if (last == null) { c.setCamp(null); return true; }
        BlockPos pos = last.pos();
        Block block = last.block();
        if (world.getBlockState(pos).isOf(block)) {
            if (c.freeSlots() == 0) throw new TaskFailed("Ransel penuh");
            world.breakBlock(pos, false, c);
            c.store(new ItemStack(block));
            c.swingHand(Hand.MAIN_HAND);
        }
        c.forgetLastPlaced();
        return false;
    }
}
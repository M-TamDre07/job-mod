package com.jobmod.mod;

import com.jobmod.core.CampPlan;
import net.minecraft.block.Blocks;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.Registries;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

import java.util.List;

/** Mendirikan tenda dari wol atau papan yang benar-benar ada di ransel. */
final class CampTask implements Task {
    private final Travel travel = new Travel();
    private BlockPos site;
    private int next, delay;

    @Override public String describe() { return "mendirikan kemah"; }
    @Override public NbtCompound save() { return Task.data("camp"); }
    @Override public String progress() { return next + "/" + CampPlan.cover().size(); }

    static boolean cover(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem() instanceof BlockItem
                && (stack.isIn(ItemTags.WOOL) || stack.isIn(ItemTags.PLANKS));
    }

    static int coverCount(CompanionEntity c) {
        int n = 0;
        for (int i = 0; i < c.backpack().size(); i++) {
            if (cover(c.backpack().getStack(i))) n += c.backpack().getStack(i).getCount();
        }
        return n;
    }

    @Override
    public boolean tick(CompanionEntity c, ServerWorld world) {
        if (c.hasCamp() && site == null) throw new TaskFailed("Kemahku masih berdiri, bongkar dulu");
        List<int[]> plan = CampPlan.cover();
        if (site == null) {
            if (coverCount(c) < plan.size()) {
                if (!sawPlanks(c)) c.doFirst(Tasks.chop(4, ""));
                return false;
            }
            site = BlockPos.findClosest(c.getBlockPos(), 10, 3, p -> suitable(c, world, p)).map(BlockPos::toImmutable)
                    .orElseThrow(() -> new TaskFailed("Tidak ada tanah datar yang aman untuk kemah di sini"));
        }
        if (!travel.reach(c, world, site.add(0, 0, -4), 1.2, false)) return false;
        if (--delay > 0) return false;
        delay = 6;
        if (next < plan.size()) {
            int[] o = plan.get(next++);
            placeCover(c, world, site.add(o[0], o[1], o[2]));
            return false;
        }
        BlockPos fire = site.add(CampPlan.CAMPFIRE[0], CampPlan.CAMPFIRE[1], CampPlan.CAMPFIRE[2]);
        if (c.has(Items.CAMPFIRE) && Work.place(c, world, fire, Blocks.CAMPFIRE.getDefaultState(), Items.CAMPFIRE)) {
            c.rememberPlaced(fire, Blocks.CAMPFIRE);
        }
        c.setCamp(site);
        Services.reward(c, "campsite", 10);
        return true;
    }

    private static void placeCover(CompanionEntity c, ServerWorld world, BlockPos pos) {
        for (int i = 0; i < c.backpack().size(); i++) {
            ItemStack stack = c.backpack().getStack(i);
            if (!cover(stack)) continue;
            Item item = stack.getItem();
            if (Work.place(c, world, pos, ((BlockItem) item).getBlock().getDefaultState(), item)) {
                c.rememberPlaced(pos, ((BlockItem) item).getBlock());
                c.swingHand(Hand.MAIN_HAND);
            }
            return;
        }
    }

    /** Ubah satu kayu di ransel menjadi 4 papan. */
    private static boolean sawPlanks(CompanionEntity c) {
        for (int i = 0; i < c.backpack().size(); i++) {
            ItemStack stack = c.backpack().getStack(i);
            if (stack.isEmpty()) continue;
            Identifier id = Registries.ITEM.getId(stack.getItem());
            if (!id.getNamespace().equals("minecraft") || !id.getPath().endsWith("_log")
                    || id.getPath().startsWith("stripped")) continue;
            Item planks = Registries.ITEM.get(new Identifier(id.getPath().replace("_log", "_planks")));
            if (planks == Items.AIR || c.take(stack.getItem(), 1) < 1) continue;
            c.store(new ItemStack(planks, 4));
            return true;
        }
        return false;
    }

    private static boolean suitable(CompanionEntity c, ServerWorld world, BlockPos center) {
        if (world.isNearOccupiedPointOfInterest(center)) return false;
        for (int x = -1; x <= 1; x++) {
            for (int z = -4; z <= 1; z++) {
                BlockPos floor = center.add(x, -1, z);
                if (!world.getBlockState(floor).isSolidBlock(world, floor)) return false;
                for (int y = 0; y <= 2; y++) {
                    BlockPos pos = center.add(x, y, z);
                    if (!world.getBlockState(pos).isReplaceable() || !world.getFluidState(pos).isEmpty()
                            || !Work.mayChange(c, world, pos)) return false;
                }
            }
        }
        return !Work.builtNearby(world, center, 6);
    }
}
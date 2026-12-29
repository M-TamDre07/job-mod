package com.jobmod.mod;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.CropBlock;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameRules;
import net.minecraft.world.LightType;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** Pekerjaan nyata: tebang pohon alami, panen + tanam ulang, pasang obor, kumpulkan barang. */
final class WorkGoal extends Goal {
    private final CompanionEntity self;
    private final Set<BlockPos> unreachable = new HashSet<>();
    private CompanionEntity.Mode job;
    private BlockPos target;
    private ItemEntity item;
    private int cooldown, elapsed, working;
    WorkGoal(CompanionEntity self) {
        this.self = self;
        setControls(EnumSet.of(Control.MOVE, Control.LOOK));
    }
    @Override
    public boolean canStart() {
        CompanionEntity.Mode mode = self.mode();
        boolean isWork = mode == CompanionEntity.Mode.CHOP || mode == CompanionEntity.Mode.FARM
                || mode == CompanionEntity.Mode.TORCH || mode == CompanionEntity.Mode.COLLECT;
        if (!self.hasActiveHire() || !isWork || self.inCombat() || self.hasTasks() || --cooldown > 0) return false;
        cooldown = 20;
        if (!(self.getWorld() instanceof ServerWorld world)) return false;
        job = mode; target = null; item = null;
        if (mode == CompanionEntity.Mode.COLLECT) {
            List<ItemEntity> items = world.getEntitiesByClass(ItemEntity.class, self.getBoundingBox().expand(12), ItemEntity::isAlive);
            item = items.stream().min((a, b) -> Float.compare(self.distanceTo(a), self.distanceTo(b))).orElse(null);
            return item != null;
        }
        if (!world.getGameRules().getBoolean(GameRules.DO_MOB_GRIEFING)) {
            self.fail("Aturan mobGriefing mati, tidak boleh mengubah blok");
            return false;
        }
        if (mode == CompanionEntity.Mode.TORCH && !self.backpack().containsAny(s -> s.isOf(Items.TORCH))) {
            self.fail("Tidak ada obor di ransel");
            return false;
        }
        Optional<BlockPos> found = BlockPos.findClosest(self.getBlockPos(), 10, 5,
                pos -> !unreachable.contains(pos) && wanted(world, pos));
        target = found.map(BlockPos::toImmutable).orElse(null);
        return target != null;
    }
    private boolean wanted(ServerWorld world, BlockPos pos) {
        BlockState state = world.getBlockState(pos);
        if (!Work.mayChange(self, world, pos)) return false;
        return switch (job) {
            case CHOP -> state.isIn(BlockTags.LOGS) && Work.naturalTree(world, pos);
            case FARM -> state.getBlock() instanceof CropBlock crop && crop.isMature(state);
            case TORCH -> state.isAir() && world.getFluidState(pos).isEmpty()
                    && world.getLightLevel(LightType.BLOCK, pos) < 8
                    && Blocks.TORCH.getDefaultState().canPlaceAt(world, pos);
            default -> false;
        };
    }
    @Override
    public boolean shouldContinue() {
        if (!self.hasActiveHire() || self.mode() != job || self.inCombat() || self.hasTasks() || elapsed > 200) return false;
        if (job == CompanionEntity.Mode.COLLECT) return item != null && item.isAlive();
        return target != null && self.getWorld() instanceof ServerWorld world && wanted(world, target);
    }
    @Override public void start() { elapsed = 0; working = 0; }
    @Override
    public void stop() {
        if (elapsed > 200 && target != null) {
            if (unreachable.size() > 32) unreachable.clear();
            unreachable.add(target);
            self.fail("Target tidak bisa dijangkau");
        }
        target = null; item = null; self.getNavigation().stop();
    }
    @Override public boolean shouldRunEveryTick() { return true; }
    @Override
    public void tick() {
        elapsed++;
        ServerWorld world = (ServerWorld) self.getWorld();
        if (job == CompanionEntity.Mode.COLLECT) { collect(); return; }
        self.getLookControl().lookAt(target.getX() + 0.5, target.getY() + 0.5, target.getZ() + 0.5);
        double dx = target.getX() + 0.5 - self.getX();
        double dz = target.getZ() + 0.5 - self.getZ();
        double dy = target.getY() - self.getY();
        if (dx * dx + dz * dz > 6.5 || dy < -2 || dy > 6) {
            if (elapsed % 10 == 1) self.getNavigation().startMovingTo(target.getX() + 0.5,
                    Math.min(target.getY(), self.getY() + 1), target.getZ() + 0.5, 1.0);
            return;
        }
        self.getNavigation().stop();
        if (working % 8 == 0) self.swingHand(Hand.MAIN_HAND);
        if (++working < (job == CompanionEntity.Mode.CHOP ? 30 : 12)) return;
        perform(world);
        target = null; cooldown = 5;
    }
    private void collect() {
        if (self.squaredDistanceTo(item) > 4) {
            if (elapsed % 10 == 1) self.getNavigation().startMovingTo(item, 1.0);
            return;
        }
        ItemStack stack = item.getStack().copy();
        ItemStack rest = self.backpack().addStack(stack);
        if (rest.getCount() == item.getStack().getCount()) {
            self.fail("Ransel penuh"); cooldown = 200;
        } else Services.reward(self, "inventory", 2);
        if (rest.isEmpty()) item.discard(); else item.setStack(rest);
        item = null;
    }
    private void perform(ServerWorld world) {
        BlockState state = world.getBlockState(target);
        if (job == CompanionEntity.Mode.TORCH) {
            if (self.backpack().removeItem(Items.TORCH, 1).isEmpty()) return;
            world.setBlockState(target, Blocks.TORCH.getDefaultState());
            Services.reward(self, "torch_lighting", 3);
            return;
        }
        if (self.freeSlots() == 0) { self.fail("Ransel penuh"); return; }
        ItemStack tool = self.bestTool(state);
        List<ItemStack> drops = Block.getDroppedStacks(state, world, target, null, self, tool);
        if (job == CompanionEntity.Mode.FARM && state.getBlock() instanceof CropBlock crop) {
            boolean replant = false;
            for (ItemStack drop : drops) if (drop.isOf(crop.asItem()) && !drop.isEmpty()) {
                drop.decrement(1); replant = true; break;
            }
            if (replant) world.setBlockState(target, crop.withAge(0));
            else world.breakBlock(target, false, self);
            Services.reward(self, "farming", 6);
        } else {
            world.breakBlock(target, false, self);
            self.wearOut(tool);
            Services.reward(self, "mining", 5);
        }
        self.exhaust(0.1f);
        drops.stream().filter(s -> !s.isEmpty()).forEach(self::store);
    }
}
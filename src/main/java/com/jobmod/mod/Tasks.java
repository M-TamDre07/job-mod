package com.jobmod.mod;

import com.jobmod.core.BlockKnowledge;
import com.jobmod.core.ItemNames;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.loot.LootTables;
import net.minecraft.loot.context.LootContextParameterSet;
import net.minecraft.loot.context.LootContextParameters;
import net.minecraft.loot.context.LootContextTypes;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

final class Tasks {
    private Tasks() {}
    static Task goTo(BlockPos target) {
        Travel travel = new Travel();
        return new Task() {
            public boolean tick(CompanionEntity c, ServerWorld world) { return travel.reach(c, world, target, 2, false); }
            public NbtCompound save() { NbtCompound n = Task.data("goto"); n.putLong("pos", target.asLong()); return n; }
            public String describe() { return "jalan ke " + target.getX() + " " + target.getY() + " " + target.getZ(); }
        };
    }
    static Task load(NbtCompound n) {
        int left = Math.max(1, Math.min(256, n.getInt("left")));
        return switch (n.getString("type")) {
            case "goto" -> goTo(BlockPos.fromLong(n.getLong("pos")));
            case "chop" -> chop(left, n.getString("what"));
            case "mine" -> mine(n.getString("what"), left);
            case "strip" -> { Direction d = Direction.byName(n.getString("what")); yield d == null ? null : stripMine(d, left); }
            case "fish" -> fish(left);
            case "craft" -> new CraftTask(n.getString("what"), left);
            case "camp" -> new CampTask();
            case "pack" -> new PackTask();
            case "horse" -> new HorseTask();
            default -> null;
        };
    }
    static NbtCompound data(String type, String what, int left) {
        NbtCompound n = Task.data(type); n.putString("what", what); n.putInt("left", left); return n;
    }
    static Task chop(int count, String log) {
        return new Harvest("menebang " + count + " kayu", "chop", log, count, (c, w, p) -> {
            BlockState s = w.getBlockState(p);
            return s.isIn(BlockTags.LOGS) && (log.isEmpty() || Work.id(s).equals(log)) && Work.naturalTree(w, p);
        }, false);
    }
    static Task mine(String ore, int count) {
        List<String> ids = ItemNames.oreBlocks(ore);
        return new Harvest("menambang " + count + " " + ore, "mine", ore, count,
                (c, w, p) -> {
                    BlockState state = w.getBlockState(p);
                    return ids.contains(Work.id(state)) || Work.matchesOre(state, ore);
                }, true);
    }
    private interface Wanted { boolean test(CompanionEntity c, ServerWorld world, BlockPos pos); }
    private static final class Harvest implements Task {
        private final String name;
        private final Wanted wanted;
        private final boolean mayDig;
        private final Travel travel = new Travel();
        private final Set<BlockPos> skipped = new HashSet<>();
        private final String type, what;
        private final int total;
        private int left, working;
        private BlockPos target;
        Harvest(String name, String type, String what, int count, Wanted wanted, boolean mayDig) {
            this.name = name; this.type = type; this.what = what; this.total = count;
            this.left = count; this.wanted = wanted; this.mayDig = mayDig;
        }
        private BlockPos findBestTarget(CompanionEntity c, ServerWorld world) {
            record Candidate(BlockPos pos, double score) {}
            List<Candidate> candidates = new ArrayList<>();
            BlockPos center = c.getBlockPos();
            int inspected = 0;
            for (BlockPos pos : BlockPos.iterate(center.add(-8, -4, -8), center.add(8, 4, 8))) {
                if (++inspected > 2601) break;
                if (!world.isChunkLoaded(pos.getX() >> 4, pos.getZ() >> 4)) continue;
                if (skipped.contains(pos) || !wanted.test(c, world, pos)) continue;
                BlockKnowledge.Assessment assessment = Work.assess(c, world, pos);
                if (!assessment.safeToHarvest()) continue;
                candidates.add(new Candidate(pos.toImmutable(), assessment.priority()));
            }
            candidates.sort((a, b) -> Double.compare(b.score(), a.score()));
            // Expensive nearby-structure checks are only run for the best candidates.
            for (Candidate candidate : candidates.stream().limit(24).toList()) {
                if (Work.refusal(c, world, candidate.pos()) == null) return candidate.pos();
            }
            return null;
        }

        @Override public String describe() { return name; }
        @Override public NbtCompound save() { return data(type, what, left); }
        @Override public String progress() { return (total - left) + "/" + total; }
        @Override
        public boolean tick(CompanionEntity c, ServerWorld world) {
            if (target == null || !wanted.test(c, world, target)) {
                if (c.age % 40 != 0) return false;
                target = findBestTarget(c, world);
                if (target == null) throw new TaskFailed("Tidak ada target yang dikenali dan aman di sekitar untuk " + name);
                working = 0;
            }
            BlockState state = world.getBlockState(target);
            if (state.isToolRequired() && !c.bestTool(state).isSuitableFor(state)) {
                String tier = state.isIn(BlockTags.NEEDS_DIAMOND_TOOL) ? "diamond" : state.isIn(BlockTags.NEEDS_IRON_TOOL)
                        ? "iron" : state.isIn(BlockTags.NEEDS_STONE_TOOL) ? "stone" : "wooden";
                c.doFirst(new CraftTask(tier + "_pickaxe", 1)); return false;
            }
            c.getLookControl().lookAt(target.getX() + 0.5, target.getY() + 0.5, target.getZ() + 0.5);
            try {
                if (!travel.reach(c, world, target, 3, mayDig)) return false;
            } catch (TaskFailed unreachable) {
                skipped.add(target);
                if (skipped.size() > 8) throw unreachable;
                target = null; return false;
            }
            if (working % 6 == 0) c.swingHand(Hand.MAIN_HAND);
            c.hold(c.bestTool(state));
            if (++working < Work.breakTicks(c, world, target) * c.speedFactor("mining")) return false;
            if (Work.refusal(c, world, target) == null) {
                Work.breakBlock(c, world, target);
                Services.reward(c, "mining", 5);
                left--;
            }
            target = null; return left <= 0;
        }
    }

    static Task stripMine(Direction direction, int length) {
        Travel travel = new Travel();
        return new Task() {
            private BlockPos start;
            private int step, working;
            public String describe() { return "menggali terowongan " + length + " blok"; }
            public NbtCompound save() { return data("strip", direction.getName(), length - step); }
            public String progress() { return step + "/" + length; }
            public boolean tick(CompanionEntity c, ServerWorld world) {
                if (start == null) start = c.getBlockPos().toImmutable();
                BlockPos feet = start.offset(direction, step + 1);
                if (world.getBlockState(feet.down()).getCollisionShape(world, feet.down()).isEmpty())
                    throw new TaskFailed("Terowongan berhenti: di depan ada jurang");
                for (BlockPos pos : List.of(feet.up(), feet)) {
                    if (!world.getFluidState(pos).isEmpty()) throw new TaskFailed("Terowongan berhenti: ada cairan");
                    if (world.getBlockState(pos).getCollisionShape(world, pos).isEmpty()) continue;
                    String why = Work.refusal(c, world, pos);
                    if (why != null) throw new TaskFailed("Terowongan berhenti: " + why);
                    if (working % 6 == 0) c.swingHand(Hand.MAIN_HAND);
                    c.hold(c.bestTool(world.getBlockState(pos)));
                    if (++working >= Work.breakTicks(c, world, pos)) { Work.breakBlock(c, world, pos); working = 0; }
                    return false;
                }
                if (!travel.reach(c, world, feet, 0.8, false)) return false;
                for (BlockPos base : List.of(feet, feet.up())) {
                    for (Direction d : Direction.values()) {
                        BlockPos side = base.offset(d);
                        if (Work.id(world.getBlockState(side)).endsWith("_ore") && Work.refusal(c, world, side) == null
                                && !side.equals(feet.down())) Work.breakBlock(c, world, side);
                    }
                }
                if (step % 8 == 4) Work.place(c, world, feet, Blocks.TORCH.getDefaultState(), Items.TORCH);
                Services.reward(c, "mining", 2);
                return ++step >= length;
            }
        };
    }

    static Task fish(int count) {
        Travel travel = new Travel();
        return new Task() {
            private BlockPos water;
            private int left = count, wait;
            public String describe() { return "memancing " + count + " kali"; }
            public NbtCompound save() { return data("fish", "", left); }
            public String progress() { return (count - left) + "/" + count; }
            public boolean tick(CompanionEntity c, ServerWorld world) {
                if (!c.has(Items.FISHING_ROD)) { c.doFirst(new CraftTask("fishing_rod", 1)); return false; }
                if (water == null) {
                    Predicate<BlockPos> open = p -> world.getFluidState(p).isIn(FluidTags.WATER)
                            && world.getFluidState(p).isStill() && world.getBlockState(p.up()).isAir();
                    water = BlockPos.findClosest(c.getBlockPos(), 16, 6, open).map(BlockPos::toImmutable)
                            .orElseThrow(() -> new TaskFailed("Tidak ada air di dekat sini"));
                }
                if (!travel.reach(c, world, water, 4, false)) return false;
                ItemStack rod = c.stack(Items.FISHING_ROD);
                c.hold(rod);
                c.getLookControl().lookAt(water.getX() + 0.5, water.getY() + 1, water.getZ() + 0.5);
                if (wait == 0) { wait = (int) ((100 + c.getRandom().nextInt(400)) * c.speedFactor("exploration")); c.swingHand(Hand.MAIN_HAND); }
                if (--wait > 0) return false;
                if (c.freeSlots() == 0) throw new TaskFailed("Ransel penuh");
                LootContextParameterSet set = new LootContextParameterSet.Builder(world)
                        .add(LootContextParameters.ORIGIN, c.getPos())
                        .add(LootContextParameters.TOOL, rod)
                        .add(LootContextParameters.THIS_ENTITY, c).build(LootContextTypes.FISHING);
                world.getServer().getLootManager().getLootTable(LootTables.FISHING_GAMEPLAY).generateLoot(set).forEach(c::store);
                world.spawnParticles(ParticleTypes.SPLASH, water.getX() + 0.5, water.getY() + 1, water.getZ() + 0.5,
                        12, 0.2, 0.1, 0.2, 0.0);
                c.wearOut(rod); Services.reward(c, "exploration", 4);
                return --left <= 0;
            }
        };
    }
}
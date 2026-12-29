package com.jobmod.mod;

import com.jobmod.core.CraftPlanner;
import com.jobmod.core.CraftPlanner.Step;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.FurnaceBlockEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.Registries;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

import java.util.List;
import java.util.Map;

/** Membuat barang: cek resep, kumpulkan bahan, pasang meja/tungku, rakit atau lebur. */
final class CraftTask implements Task {
    private final String item;
    private final int amount;
    private final Travel travel = new Travel();
    private Task gathering;
    private Step step;
    private BlockPos station;
    private int baseline = -1, made, delay, waited, fed;

    CraftTask(String item, int amount) { this.item = item; this.amount = amount; }
    @Override public String describe() { return "membuat " + amount + " " + item; }
    @Override public NbtCompound save() { return Tasks.data("craft", item, Math.max(1, amount - made)); }
    @Override public String progress() { return made + "/" + amount; }
    private static Item item(String id) { return Registries.ITEM.get(new Identifier(id)); }

    @Override
    public boolean tick(CompanionEntity c, ServerWorld world) {
        if (baseline < 0) baseline = c.backpack().count(item(item));
        if (gathering != null) {
            if (gathering.tick(c, world)) gathering = null;
            return false;
        }
        if (step == null) {
            made = Math.max(0, c.backpack().count(item(item)) - baseline);
            if (made >= amount) return true;
            CraftPlanner.Plan plan = Workshop.planner(world.getServer(), Workshop.logsNearby(world, c.getBlockPos()))
                    .plan(item, amount - made, c.inventoryMap(), find(c, world, false) != null, find(c, world, true) != null)
                    .orElseThrow(() -> new TaskFailed("Aku tidak bisa membuat " + item + ": bahannya tidak bisa kucari sendiri"));
            step = plan.steps().get(0);
            station = null; waited = fed = 0; delay = 10;
        }
        switch (step.kind()) {
            case GATHER -> { gathering = gather(step.item(), step.amount()); step = null; }
            case CRAFT -> craft(c, world);
            case SMELT -> smelt(c, world);
        }
        return false;
    }

    private static Task gather(String id, int count) {
        if (id.endsWith("_log")) return Tasks.chop(count, id);
        Map<String, String> ores = Map.of("cobblestone", "stone", "cobbled_deepslate", "stone", "raw_iron", "iron",
                "raw_gold", "gold", "raw_copper", "copper", "coal", "coal", "diamond", "diamond",
                "redstone", "redstone", "lapis_lazuli", "lapis", "emerald", "emerald");
        if (ores.containsKey(id)) return Tasks.mine(ores.get(id), count);
        if (id.equals("quartz")) return Tasks.mine("quartz", count);
        throw new TaskFailed("Aku belum tahu cara mengumpulkan " + id);
    }

    private BlockPos find(CompanionEntity c, ServerWorld world, boolean furnace) {
        return BlockPos.findClosest(c.getBlockPos(), 8, 3, p -> {
            if (!furnace) return world.getBlockState(p).isOf(Blocks.CRAFTING_TABLE);
            return world.getBlockState(p).isOf(Blocks.FURNACE)
                    && world.getBlockEntity(p) instanceof FurnaceBlockEntity f && f.isEmpty();
        }).map(BlockPos::toImmutable).orElse(null);
    }

    private boolean atStation(CompanionEntity c, ServerWorld world, boolean furnace) {
        if (station == null) {
            station = find(c, world, furnace);
            if (station == null) {
                Item block = furnace ? Items.FURNACE : Items.CRAFTING_TABLE;
                for (Direction d : Direction.Type.HORIZONTAL) {
                    BlockPos pos = c.getBlockPos().offset(d);
                    if (world.getBlockState(pos.down()).isSolidBlock(world, pos.down()) && Work.place(c, world, pos,
                            (furnace ? Blocks.FURNACE : Blocks.CRAFTING_TABLE).getDefaultState(), block)) {
                        station = pos.toImmutable(); break;
                    }
                }
                if (station == null) throw new TaskFailed("Tidak ada tempat aman untuk memasang " + (furnace ? "tungku" : "meja kerja"));
            }
        }
        return travel.reach(c, world, station, 3, false);
    }

    private void craft(CompanionEntity c, ServerWorld world) {
        if (step.recipe().table() && !atStation(c, world, false)) return;
        if (--delay > 0) return;
        Map<String, Integer> have = c.inventoryMap();
        for (int n = 0; n < step.amount(); n++) {
            java.util.List<Item> chosen = new java.util.ArrayList<>();
            for (List<String> slot : step.recipe().slots()) {
                String pick = slot.stream().filter(o -> have.getOrDefault(o, 0) > 0).findFirst().orElse(null);
                if (pick == null) { step = null; return; }
                have.merge(pick, -1, Integer::sum); chosen.add(item(pick));
            }
            if (c.freeSlots() == 0) throw new TaskFailed("Ransel penuh");
            for (Item ingredient : chosen) {
                c.take(ingredient, 1);
                Item remainder = ingredient.getRecipeRemainder();
                if (remainder != null) c.store(new ItemStack(remainder));
            }
            c.store(new ItemStack(item(step.item()), step.recipe().count()));
        }
        c.swingHand(Hand.MAIN_HAND); Services.reward(c, "crafting", 3); step = null;
    }

    private void smelt(CompanionEntity c, ServerWorld world) {
        if (!atStation(c, world, true)) return;
        BlockEntity entity = world.getBlockEntity(station);
        if (!(entity instanceof FurnaceBlockEntity furnace)) throw new TaskFailed("Tungkunya hilang");
        if (fed == 0) {
            String input = step.recipe().slots().get(0).stream().filter(o -> c.backpack().count(item(o)) > 0)
                    .findFirst().orElse(null);
            if (input == null) { step = null; return; }
            fed = c.take(item(input), Math.min(64, step.amount()));
            furnace.setStack(0, new ItemStack(item(input), fed));
        }
        if (furnace.getStack(1).isEmpty() && !furnace.getStack(0).isEmpty()) feedFuel(c, furnace);
        ItemStack out = furnace.getStack(2);
        boolean done = furnace.getStack(0).isEmpty() && !out.isEmpty();
        if (!done && ++waited < 220 * fed) return;
        if (!out.isEmpty()) c.store(furnace.removeStack(2));
        if (!furnace.getStack(0).isEmpty()) c.store(furnace.removeStack(0));
        furnace.markDirty();
        if (!done) throw new TaskFailed("Peleburan tidak selesai");
        Services.reward(c, "smelting", 4); step = null;
    }

    private void feedFuel(CompanionEntity c, FurnaceBlockEntity furnace) {
        int left = furnace.getStack(0).getCount();
        for (int i = 0; i < c.backpack().size(); i++) {
            ItemStack stack = c.backpack().getStack(i);
            String id = Registries.ITEM.getId(stack.getItem()).getPath();
            boolean fuel = id.equals("coal") || id.equals("charcoal") || id.endsWith("_planks") || id.endsWith("_log");
            if (stack.isEmpty() || !fuel || !AbstractFurnaceBlockEntity.canUseAsFuel(stack)) continue;
            int perItem = id.equals("coal") || id.equals("charcoal") ? 8 : 1;
            furnace.setStack(1, c.backpack().removeStack(i, Math.min(stack.getCount(), (left + perItem - 1) / perItem)));
            return;
        }
        if (waited > 40) { c.store(furnace.removeStack(0)); throw new TaskFailed("Aku tidak punya bahan bakar"); }
    }
}
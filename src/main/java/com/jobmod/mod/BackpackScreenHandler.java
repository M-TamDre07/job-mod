package com.jobmod.mod;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.BlockItem;
import net.minecraft.registry.Registries;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

/** 72 slot dalam 2 halaman. Semua slot tersinkron; halaman hanya mengatur slot yang tampil. */
public class BackpackScreenHandler extends ScreenHandler {
    private static final int SIZE = CompanionEntity.BACKPACK_SIZE;

    private final Predicate<PlayerEntity> usable;
    private int page;

    public BackpackScreenHandler(int syncId, PlayerInventory inventory) {
        this(syncId, inventory, new SimpleInventory(SIZE), p -> true);
    }

    public BackpackScreenHandler(int syncId, PlayerInventory inventory, Inventory backpack, Predicate<PlayerEntity> usable) {
        super(ModContent.BACKPACK, syncId);
        this.usable = usable;
        checkSize(backpack, SIZE);
        for (int i = 0; i < SIZE; i++) {
            final int index = i;
            addSlot(new Slot(backpack, i, 8 + (i % 9) * 18, 18 + ((i % 36) / 9) * 18) {
                @Override
                public boolean isEnabled() { return index / 36 == page; }
            });
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inventory, col + row * 9 + 9, 8 + col * 18, 104 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col, 8 + col * 18, 162));
    }

    public static final int SORT = 0;
    public int page() { return page; }

    /** Urutkan ransel di server: alat, makanan, blok, lalu lainnya. Tumpukan sejenis digabung. */
    @Override
    public boolean onButtonClick(PlayerEntity player, int id) {
        if (id != SORT || !canUse(player)) return false;
        List<ItemStack> items = new ArrayList<>();
        for (int i = 0; i < SIZE; i++) {
            ItemStack stack = slots.get(i).getStack();
            if (!stack.isEmpty()) items.add(stack.copy());
        }
        items.sort(Comparator.<ItemStack>comparingInt(s -> s.isDamageable() ? 0 : s.isFood() ? 1
                        : s.getItem() instanceof BlockItem ? 2 : 3)
                .thenComparing(s -> Registries.ITEM.getId(s.getItem()).toString()));
        SimpleInventory merged = new SimpleInventory(SIZE);
        items.forEach(merged::addStack);
        for (int i = 0; i < SIZE; i++) slots.get(i).setStack(merged.getStack(i));
        sendContentUpdates();
        return true;
    }

    public void setPage(int newPage) { page = newPage == 1 ? 1 : 0; }

    @Override
    public ItemStack quickMove(PlayerEntity player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasStack()) return ItemStack.EMPTY;
        ItemStack stack = slot.getStack();
        ItemStack original = stack.copy();
        boolean moved = index < SIZE
                ? insertItem(stack, SIZE, slots.size(), true)
                : insertItem(stack, 0, SIZE, false);
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setStack(ItemStack.EMPTY);
        else slot.markDirty();
        return original;
    }

    @Override
    public boolean canUse(PlayerEntity player) { return usable.test(player); }
}
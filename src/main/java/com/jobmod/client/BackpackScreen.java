package com.jobmod.client;

import com.jobmod.mod.BackpackScreenHandler;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.screen.slot.Slot;
import net.minecraft.text.Text;

public class BackpackScreen extends HandledScreen<BackpackScreenHandler> {
    public BackpackScreen(BackpackScreenHandler handler, PlayerInventory inventory, Text title) {
        super(handler, inventory, title);
        backgroundHeight = 186;
        playerInventoryTitleY = 93;
    }
    @Override
    protected void init() {
        super.init();
        for (int page = 0; page < 2; page++) {
            final int p = page;
            addDrawableChild(ButtonWidget.builder(Text.literal("Hal " + (p + 1)), b -> handler.setPage(p))
                    .dimensions(x + 102 + p * 34, y + 3, 32, 13).build());
        }
        addDrawableChild(ButtonWidget.builder(Text.literal("Rapikan"),
                        b -> client.interactionManager.clickButton(handler.syncId, BackpackScreenHandler.SORT))
                .dimensions(x + 52, y + 3, 46, 13).build());
    }
    @Override
    protected void drawBackground(DrawContext context, float delta, int mouseX, int mouseY) {
        context.fill(x, y, x + backgroundWidth, y + backgroundHeight, 0xFFC6C6C6);
        for (Slot slot : handler.slots) if (slot.isEnabled()) {
            context.fill(x + slot.x - 1, y + slot.y - 1, x + slot.x + 17, y + slot.y + 17, 0xFF8B8B8B);
        }
    }
    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderBackground(context); super.render(context, mouseX, mouseY, delta); drawMouseoverTooltip(context, mouseX, mouseY);
    }
}
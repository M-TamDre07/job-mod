package com.jobmod.client;

import com.jobmod.core.CharacterId;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

/** Perintah sekali klik tanpa membuka menu penuh. */
class QuickScreen extends Screen {
    private static final String[][] COMMANDS = {
            {"Ikuti aku", "ikuti aku"}, {"Diam", "diam"}, {"Ke sini", "ke sini"},
            {"Tebang kayu", "tebang 16 kayu"}, {"Cari besi", "cari besi 8"}, {"Mancing", "mancing 5"},
            {"Buat kemah", "buat kemah"}, {"Bongkar kemah", "bongkar kemah"}, {"Cari kuda", "cari kuda"},
            {"Bertani", "bertani"}, {"Status", "status"}, {"Berhenti", "berhenti"}};

    QuickScreen() { super(Text.literal("Perintah cepat")); }

    @Override
    public boolean shouldPause() { return false; }

    @Override
    protected void init() {
        for (int i = 0; i < COMMANDS.length; i++) {
            final String command = COMMANDS[i][1];
            addDrawableChild(ButtonWidget.builder(Text.literal(COMMANDS[i][0]), b -> {
                JobModClient.send("chat", command, CharacterId.JOB);
                client.setScreen(null);
            }).dimensions(width / 2 - 154 + (i % 3) * 104, height / 2 - 42 + (i / 3) * 22, 100, 20).build());
        }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fill(width / 2 - 160, height / 2 - 60, width / 2 + 160, height / 2 + 50, 0xC0101418);
        context.drawText(textRenderer, "Perintah cepat untuk Job", width / 2 - 154, height / 2 - 54, 0xFFFFFFFF, false);
        super.render(context, mouseX, mouseY, delta);
    }
}
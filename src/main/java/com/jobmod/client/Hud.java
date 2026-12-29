package com.jobmod.client;

import com.google.gson.Gson;
import com.jobmod.mod.ServerNet;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

/** Panel kecil di pojok kiri atas: darah, lapar, kegiatan, dan posisi Job. H untuk sembunyikan, G menu cepat. */
final class Hud {
    private static final class Status {
        String name = "", activity = "", direction = "";
        float health, maxHealth = 20;
        int hunger, distance;
    }
    private static final Gson GSON = new Gson();
    private static Status status;
    private static int age;
    private static boolean visible = true;
    private Hud() {}

    static void register() {
        KeyBinding toggle = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.job_mod.hud", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_H, "category.job_mod"));
        KeyBinding quick = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.job_mod.quick", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_G, "category.job_mod"));
        ClientPlayNetworking.registerGlobalReceiver(ServerNet.STATUS, (client, handler, buf, sender) -> {
            String json = buf.readString(2000);
            client.execute(() -> { status = GSON.fromJson(json, Status.class); age = 0; });
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            age++;
            while (toggle.wasPressed()) visible = !visible;
            while (quick.wasPressed()) if (client.player != null && client.currentScreen == null) client.setScreen(new QuickScreen());
        });
        HudRenderCallback.EVENT.register((context, delta) -> {
            MinecraftClient client = MinecraftClient.getInstance();
            Status s = status;
            if (!visible || s == null || age > 60 || client.options.hudHidden || client.currentScreen != null) return;
            context.fill(4, 4, 136, 46, 0x90101418);
            context.drawText(client.textRenderer, s.name + "  " + (s.distance < 0 ? s.direction
                    : s.distance + " blok " + s.direction), 8, 8, 0xFFFFFFFF, false);
            bar(context, 8, 19, s.health / s.maxHealth, 0xFFE0524E);
            bar(context, 8, 25, s.hunger / 20f, 0xFFD9A441);
            context.drawText(client.textRenderer, client.textRenderer.trimToWidth(s.activity, 124), 8, 33, 0xFF9FE6A0, false);
        });
    }
    private static void bar(net.minecraft.client.gui.DrawContext context, int x, int y, float part, int color) {
        context.fill(x, y, x + 124, y + 4, 0xFF2A2F36);
        context.fill(x, y, x + Math.round(124 * Math.max(0, Math.min(1, part))), y + 4, color);
    }
}

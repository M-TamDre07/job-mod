package com.jobmod.client;

import com.google.gson.Gson;
import com.jobmod.core.CharacterId;
import com.jobmod.core.Snapshot;
import com.jobmod.mod.ModContent;
import com.jobmod.mod.ServerNet;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.gui.screen.ingame.HandledScreens;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

public final class JobModClient implements ClientModInitializer {
    private static final Gson GSON = new Gson();
    static Snapshot latest;
    static CharacterId selected = CharacterId.JOB;

    @Override
    public void onInitializeClient() {
        EntityRendererRegistry.register(ModContent.JOB, ctx -> new CompanionRenderer(ctx, true));
        EntityRendererRegistry.register(ModContent.TASKA, ctx -> new CompanionRenderer(ctx, false));
        HandledScreens.register(ModContent.BACKPACK, BackpackScreen::new);
        KeyBinding open = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.job_mod.menu", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_J, "category.job_mod"));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (open.wasPressed()) if (client.player != null) send("sync", "open");
        });
        Voice.register();
        Hud.register();
        ClientPlayNetworking.registerGlobalReceiver(ServerNet.SPEECH, (client, handler, buf, sender) -> {
            CharacterId id = CharacterId.parse(buf.readString(16));
            String text = buf.readString(2000);
            client.execute(() -> Voice.speak(id, text));
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> latest = null);
        ClientPlayNetworking.registerGlobalReceiver(ServerNet.SNAPSHOT, (client, handler, buf, sender) -> {
            String json = buf.readString(ServerNet.MAX_JSON);
            client.execute(() -> {
                Snapshot s = GSON.fromJson(json, Snapshot.class);
                CharacterId id = CharacterId.parse(s.character);
                if (s.open) selected = id;
                if (id != selected) return;
                latest = s;
                if (client.currentScreen instanceof CompanionScreen screen) screen.onSnapshot();
                else if (s.open && client.currentScreen == null) client.setScreen(new CompanionScreen());
                else if (!s.notice.isEmpty() && client.player != null) client.player.sendMessage(Text.literal(s.notice), true);
            });
        });
    }
    static void send(String action, String arg) { send(action, arg, selected); }
    static void send(String action, String arg, CharacterId id) {
        PacketByteBuf buf = PacketByteBufs.create();
        buf.writeString(action, 32); buf.writeString(id.key(), 16); buf.writeString(arg, 600);
        ClientPlayNetworking.send(ServerNet.ACTION, buf);
    }
}

package com.jobmod.client;

import com.jobmod.core.AtomicJsonStore;
import com.jobmod.core.CharacterId;
import com.jobmod.core.VoiceProtocol;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import org.slf4j.LoggerFactory;

import javax.sound.sampled.*;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Tahan V untuk bicara; balasan dibacakan. Mikrofon hanya aktif selama tombol ditahan. */
final class Voice {
    /** config/job_mod/voice.json. Kunci kosong berarti memakai GEMINI_API_KEY / OPENAI_API_KEY. */
    static final class Config {
        boolean enabled = false;
        String sttProvider = "gemini";
        String sttUrl = "https://generativelanguage.googleapis.com";
        String sttModel = "gemini-3.5-flash-lite";
        String sttKey = "";
        String ttsProvider = "gemini";
        String ttsUrl = "https://generativelanguage.googleapis.com";
        String ttsModel = "gemini-3.8-flash-lite-tts";
        String ttsKey = "";
        String voiceJob = "Puck";
        String voiceTaska = "Leda";
    }

    private static final int RATE = 16000;
    private static final ExecutorService PLAYER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "jobmod-suara");
        t.setDaemon(true);
        return t;
    });

    private static Config config = new Config();
    private static volatile boolean recording;

    private Voice() {}

    static void register() {
        Path file = FabricLoader.getInstance().getConfigDir().resolve("job_mod").resolve("voice.json");
        config = AtomicJsonStore.loadOrDefault(file, Config.class, Config::new);
        if (!Files.exists(file)) {
            try {
                AtomicJsonStore.saveAtomic(file, config);
            } catch (IOException e) {
                LoggerFactory.getLogger("job_mod").warn("voice.json gagal disimpan", e);
            }
        }
        KeyBinding talk = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.job_mod.talk", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_V, "category.job_mod"));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            boolean held = talk.isPressed() && client.player != null;
            if (held && !recording && config.enabled) record(client);
            else if (!held) recording = false;
        });
    }

    private static String key(String configured, String provider) {
        if (!configured.isBlank()) return configured;
        String env = System.getenv(provider.equalsIgnoreCase("gemini") ? "GEMINI_API_KEY" : "OPENAI_API_KEY");
        return env == null ? "" : env;
    }

    private static void record(MinecraftClient client) {
        recording = true;
        notice(client, "Mendengarkan...");
        Thread thread = new Thread(() -> {
            AudioFormat format = new AudioFormat(RATE, 16, 1, true, false);
            ByteArrayOutputStream pcm = new ByteArrayOutputStream();
            try (TargetDataLine line = AudioSystem.getTargetDataLine(format)) {
                line.open(format);
                line.start();
                byte[] chunk = new byte[3200];
                while (recording && pcm.size() < RATE * 2 * 15) {
                    pcm.write(chunk, 0, line.read(chunk, 0, chunk.length));
                }
            } catch (LineUnavailableException | IllegalArgumentException e) {
                client.execute(() -> notice(client, "Mikrofon tidak bisa dibuka."));
                return;
            }
            if (pcm.size() < RATE) return; // kurang dari setengah detik
            VoiceProtocol.transcribe(config.sttProvider, config.sttUrl, config.sttModel,
                            key(config.sttKey, config.sttProvider), VoiceProtocol.wav(pcm.toByteArray(), RATE))
                    .whenComplete((text, error) -> client.execute(() -> heard(client, text, error)));
        }, "jobmod-mikrofon");
        thread.setDaemon(true);
        thread.start();
    }

    private static void heard(MinecraftClient client, String text, Throwable error) {
        if (client.player == null) return;
        if (error != null || text == null || text.isBlank()) {
            notice(client, "Suara tidak dikenali.");
            return;
        }
        String message = text.length() > 200 ? text.substring(0, 200) : text;
        notice(client, "Kamu: " + message);
        String lower = message.toLowerCase(Locale.ROOT);
        CharacterId id = lower.startsWith("taska") ? CharacterId.TASKA
                : lower.startsWith("job") ? CharacterId.JOB : JobModClient.selected;
        JobModClient.send("chat", message.replaceFirst("(?i)^(taska|job)[\\s,.:]+", ""), id);
    }

    private static void notice(MinecraftClient client, String text) {
        if (client.player != null) client.player.sendMessage(Text.literal(text), true);
    }

    static void speak(CharacterId id, String text) {
        if (!config.enabled) return;
        VoiceProtocol.speak(config.ttsProvider, config.ttsUrl, config.ttsModel, key(config.ttsKey, config.ttsProvider),
                        id == CharacterId.JOB ? config.voiceJob : config.voiceTaska, text)
                .whenComplete((wav, error) -> {
                    if (error != null) LoggerFactory.getLogger("job_mod").warn("TTS gagal: {}", error.getMessage());
                    else PLAYER.execute(() -> play(wav));
                });
    }

    private static void play(byte[] wav) {
        try (AudioInputStream in = AudioSystem.getAudioInputStream(new ByteArrayInputStream(wav));
             SourceDataLine line = AudioSystem.getSourceDataLine(in.getFormat())) {
            line.open(in.getFormat());
            line.start();
            byte[] chunk = new byte[4096];
            for (int n; (n = in.read(chunk)) > 0; ) line.write(chunk, 0, n);
            line.drain();
        } catch (IOException | UnsupportedAudioFileException | LineUnavailableException | IllegalArgumentException e) {
            LoggerFactory.getLogger("job_mod").warn("Audio gagal diputar", e);
        }
    }
}
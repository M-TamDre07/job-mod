package com.jobmod.core;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.concurrent.CompletableFuture;

/** Suara ke teks dan teks ke suara: "gemini" atau "openai" (termasuk server lokal yang kompatibel). */
public final class VoiceProtocol {
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private VoiceProtocol() {}

    /** PCM 16-bit mono little-endian dibungkus menjadi WAV. */
    public static byte[] wav(byte[] pcm, int rate) {
        ByteBuffer b = ByteBuffer.allocate(44 + pcm.length).order(ByteOrder.LITTLE_ENDIAN);
        b.put("RIFF".getBytes(StandardCharsets.US_ASCII)).putInt(36 + pcm.length)
                .put("WAVEfmt ".getBytes(StandardCharsets.US_ASCII)).putInt(16).putShort((short) 1).putShort((short) 1)
                .putInt(rate).putInt(rate * 2).putShort((short) 2).putShort((short) 16)
                .put("data".getBytes(StandardCharsets.US_ASCII)).putInt(pcm.length).put(pcm);
        return b.array();
    }

    public static CompletableFuture<String> transcribe(String provider, String url, String model, String key, byte[] wav) {
        try {
            boolean gemini = provider.equalsIgnoreCase("gemini");
            HttpRequest.Builder b;
            if (gemini) {
                String body = "{\"contents\":[{\"role\":\"user\",\"parts\":[{\"text\":\"Tuliskan persis ucapan berbahasa "
                        + "Indonesia ini. Balas hanya transkripnya.\"},{\"inline_data\":{\"mime_type\":\"audio/wav\",\"data\":\""
                        + Base64.getEncoder().encodeToString(wav) + "\"}}]}]}";
                b = HttpRequest.newBuilder(URI.create(url + "/v1beta/models/" + model + ":generateContent"))
                        .header("Content-Type", "application/json").header("x-goog-api-key", key)
                        .POST(HttpRequest.BodyPublishers.ofString(body));
            } else {
                String boundary = "jobmod" + System.nanoTime();
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                String head = "--" + boundary + "\r\nContent-Disposition: form-data; name=\"model\"\r\n\r\n" + model
                        + "\r\n--" + boundary + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"suara.wav\"\r\n"
                        + "Content-Type: audio/wav\r\n\r\n";
                out.writeBytes(head.getBytes(StandardCharsets.UTF_8)); out.writeBytes(wav);
                out.writeBytes(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
                b = HttpRequest.newBuilder(URI.create(url + "/v1/audio/transcriptions"))
                        .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                        .POST(HttpRequest.BodyPublishers.ofByteArray(out.toByteArray()));
                if (!key.isBlank()) b.header("Authorization", "Bearer " + key);
            }
            return HTTP.sendAsync(b.timeout(Duration.ofSeconds(30)).build(), HttpResponse.BodyHandlers.ofString())
                    .thenApply(r -> {
                        if (r.statusCode() != 200) throw new IllegalStateException("STT HTTP " + r.statusCode());
                        if (gemini) return LlmProtocol.text(LlmProtocol.Provider.GEMINI, r.body()).trim();
                        return JsonParser.parseString(r.body()).getAsJsonObject().get("text").getAsString().trim();
                    });
        } catch (RuntimeException e) { return CompletableFuture.failedFuture(e); }
    }

    /** Hasilnya berkas WAV. */
    public static CompletableFuture<byte[]> speak(String provider, String url, String model, String key, String voice, String text) {
        try {
            boolean gemini = provider.equalsIgnoreCase("gemini");
            JsonObject body = new JsonObject();
            HttpRequest.Builder b;
            if (gemini) {
                JsonObject t = new JsonObject(); t.addProperty("text", text);
                body = JsonParser.parseString("{\"contents\":[{\"role\":\"user\",\"parts\":[" + t + "]}],"
                        + "\"generationConfig\":{\"responseModalities\":[\"AUDIO\"],\"speechConfig\":{\"voiceConfig\":{}}}}")
                        .getAsJsonObject();
                body.getAsJsonObject("generationConfig").getAsJsonObject("speechConfig")
                        .getAsJsonObject("voiceConfig").addProperty("voice", voice);
                b = HttpRequest.newBuilder(URI.create(url + "/v1beta/models/" + model + ":generateContent"))
                        .header("x-goog-api-key", key);
            } else {
                body.addProperty("model", model); body.addProperty("voice", voice);
                body.addProperty("input", text); body.addProperty("response_format", "wav");
                b = HttpRequest.newBuilder(URI.create(url + "/v1/audio/speech"));
                if (!key.isBlank()) b.header("Authorization", "Bearer " + key);
            }
            b.header("Content-Type", "application/json").timeout(Duration.ofSeconds(30))
                    .POST(HttpRequest.BodyPublishers.ofString(body.toString()));
            return HTTP.sendAsync(b.build(), HttpResponse.BodyHandlers.ofByteArray()).thenApply(r -> {
                if (r.statusCode() != 200) throw new IllegalStateException("TTS HTTP " + r.statusCode());
                return gemini ? geminiAudio(new String(r.body(), StandardCharsets.UTF_8)) : r.body();
            });
        } catch (RuntimeException e) { return CompletableFuture.failedFuture(e); }
    }

    static byte[] geminiAudio(String body) {
        String data = JsonParser.parseString(body).getAsJsonObject().getAsJsonArray("candidates").get(0)
                .getAsJsonObject().getAsJsonObject("content").getAsJsonArray("parts").get(0).getAsJsonObject()
                .getAsJsonObject("inlineData").get("data").getAsString();
        return Base64.getDecoder().decode(data);
    }
}

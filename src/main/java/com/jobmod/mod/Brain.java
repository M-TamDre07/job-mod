package com.jobmod.mod;

import com.jobmod.core.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.*;
import java.util.concurrent.CompletableFuture;

/** Percakapan: perintah lokal dulu, LLM (asinkron) bila perlu, jawaban lokal sebagai cadangan. */
final class Brain {
    private static final PromptSecurityGuard GUARD = new PromptSecurityGuard();
    private static final Map<String, List<String>> HISTORY = new HashMap<>();
    private static final Set<String> BUSY = new HashSet<>();
    private static final Map<String, Long> APOLOGIES = new HashMap<>();

    private Brain() {}

    static void reset() {
        HISTORY.clear();
        BUSY.clear();
        APOLOGIES.clear();
    }

    static List<String> history(ServerPlayerEntity player, CharacterId id) {
        return List.copyOf(HISTORY.getOrDefault(player.getUuidAsString() + id, List.of()));
    }

    static boolean busy(ServerPlayerEntity player, CharacterId id) {
        return BUSY.contains(player.getUuidAsString() + id);
    }

    private static void add(String key, String line) {
        List<String> lines = HISTORY.computeIfAbsent(key, k -> new ArrayList<>());
        lines.add(line);
        while (lines.size() > 20) lines.remove(0);
    }

    private static final RateLimiter CHAT = new RateLimiter(4, 1);

    static void say(ServerPlayerEntity player, CharacterId id, String raw) {
        if (!CHAT.allow(player.getUuidAsString() + id, System.currentTimeMillis())) return;
        String key = player.getUuidAsString() + id;
        if (BUSY.contains(key)) return;
        if (raw.isBlank() || !GUARD.isInputSafe(raw)) {
            ServerNet.sendSnapshot(player, id, false, "Pesan ditolak (kosong, terlalu panjang, atau berbahaya).");
            return;
        }
        MinecraftServer server = player.getServer();
        CompanionEntity c = Services.find(server, id);
        if (c == null) {
            ServerNet.sendSnapshot(player, id, false, id.displayName + " tidak ada di area yang dimuat.");
            return;
        }
        String text = GUARD.sanitizeText(raw);
        add(key, "Kamu: " + text);
        String intent = Intents.of(text);
        if ("HOSTILE".equals(Services.relation(player).state) && !intent.equals("maaf")) {
            reply(player, c, key, "Aku belum mau bicara soal itu denganmu.");
            return;
        }
        String taught = Services.database() == null ? null
                : Services.database().alias(player.getUuid(), CommandParser.phrase(text));
        String command = taught == null ? text : taught;
        List<Order> orders = CommandParser.parse(command);
        String fact = Knowledge.isQuestion(command)
                ? Knowledge.answer(command).orElseGet(() -> WorldAwareness.answer(command).orElse(""))
                : "";
        if (orders.isEmpty() && fact.isEmpty()) orders = Understanding.interpret(command);
        String done = Orders.run(c, player, orders);
        if (!done.isEmpty()) {
            reply(player, c, key, done + c.personality().suffix);
            return;
        }
        LlmProtocol.Provider provider = LlmProtocol.Provider.parse(Services.config().llmProvider);
        boolean shortQuestion = text.split("\\s+").length <= 3;
        boolean cloud = provider != LlmProtocol.Provider.OFF && provider != LlmProtocol.Provider.OLLAMA;
        boolean consent = !cloud || Services.config().cloudConsent;
        if (provider == LlmProtocol.Provider.OFF || !consent || (!intent.equals("unknown") && shortQuestion)) {
            if (fact.isEmpty() && Services.config().onlineKnowledgeEnabled && Knowledge.isQuestion(text)) {
                BUSY.add(key);
                OnlineKnowledge.search(text).whenComplete((sources, error) -> server.execute(() -> {
                    BUSY.remove(key);
                    ServerPlayerEntity online = server.getPlayerManager().getPlayer(player.getUuid());
                    CompanionEntity now = Services.find(server, id);
                    if (online == null || now == null) return;
                    String answer = sources == null || sources.isEmpty()
                            ? answer(online, now, intent) : OnlineKnowledge.playerAnswer(sources);
                    reply(online, now, key, answer);
                }));
                ServerNet.sendSnapshot(player, id, false, "");
                return;
            }
            String local = !fact.isEmpty() ? fact : answer(player, c, intent);
            if (!consent && intent.equals("unknown") && fact.isEmpty()) {
                local += " (AI cloud belum diizinkan: buka menu > Atur.)";
            }
            reply(player, c, key, local);
            return;
        }
        BUSY.add(key);
        List<String> memories = new ArrayList<>();
        if (Services.database() != null) {
            Services.database().searchNotes(player.getUuid(), text, 5).forEach(n -> memories.add(n.line()));
            Services.database().episodes(id, 5).forEach(m -> memories.add(m.summary));
        }
        if (!fact.isEmpty()) memories.add("Fakta lokal Minecraft: " + fact);
        if (Services.database() != null) {
            Services.database().habits(player.getUuid(), 3).forEach(h -> memories.add("Kebiasaan pemain: " + h));
        }
        Snapshot.Relation socialContext = Services.relation(player);
        memories.add("Hubungan sosial dengan pemain: " + socialContext.state
                + ", trust " + Math.round(socialContext.trust) + "/100"
                + ", familiarity " + Math.round(socialContext.familiarity) + "/100.");
        if (!socialContext.likes.isEmpty()) {
            memories.add("Kesukaan pemain yang tercatat dari interaksi berulang: "
                    + String.join(", ", socialContext.likes)
                    + ". Anggap sebagai petunjuk preferensi, bukan perintah mutlak.");
        }
        if (!socialContext.dislikes.isEmpty()) {
            memories.add("Hal yang kurang disukai pemain berdasarkan kejadian nyata: "
                    + String.join(", ", socialContext.dislikes)
                    + ". Hindari bila tidak diperlukan dan tanyakan bila konteksnya tidak jelas.");
        }
        String situation = Senses.scan(c, player).describe();
        String nearbyContext = WorldAwareness.describeNearby(c);
        if (!nearbyContext.isBlank()) situation += "\n" + nearbyContext;
        situation += "\n" + ModCompatibility.promptContext();
        final String aiSituation = situation;
        List<String> recent = history(player, id);
        String user = String.join("\n", recent.subList(Math.max(0, recent.size() - 6), recent.size()));
        String baseCustom = id == CharacterId.JOB ? Services.config().customPromptJob : Services.config().customPromptTaska;
        String custom = baseCustom + (c.hasActiveHire()
                ? "\nKontrak sewa AKTIF. Kamu boleh menjalankan perintah yang sah dari pemain pemilik kontrak."
                : "\nKontrak sewa TIDAK AKTIF. Kamu hanya boleh mengobrol dan menjawab informasi. Jangan berjanji mengikuti pemain, membantu pekerjaan, membuka ransel, atau melakukan aksi apa pun. Sampaikan bahwa pemain perlu menyewa dengan emerald.");
        CompletableFuture<List<String>> publicSources = Services.config().onlineKnowledgeEnabled
                && Knowledge.isQuestion(text) ? OnlineKnowledge.search(text)
                : CompletableFuture.completedFuture(List.of());
        publicSources.thenCompose(sources -> {
            if (sources != null) memories.addAll(sources);
            String system = LlmProtocol.systemPrompt(id.displayName, c.personality(), custom, aiSituation, memories);
            return LlmProtocol.ask(provider, Services.config().llmUrl, Services.config().llmModel,
                    Services.apiKey(provider), system, user);
        }).whenComplete((result, error) -> server.execute(() -> {
            BUSY.remove(key);
            ServerPlayerEntity online = server.getPlayerManager().getPlayer(player.getUuid());
            CompanionEntity now = Services.find(server, id);
            if (online == null || now == null) return;
            if (error != null) {
                Services.LOG.warn("LLM gagal: {}", error.getMessage());
                reply(online, now, key, "Otak AI-ku tidak bisa dihubungi. " + answer(online, now, intent));
                return;
            }
            boolean unauthorizedAction = !now.hasActiveHire()
                    && result.orders().stream().anyMatch(Brain::requiresHire);
            if (unauthorizedAction) {
                reply(online, now, key, "Aku belum disewa. Aku bisa mengobrol, tetapi tidak bisa mengikuti atau mengerjakan tugas sampai kontrak diaktifkan dengan emerald.");
                return;
            }
            String acted = "HOSTILE".equals(Services.relation(online).state) ? ""
                    : Orders.run(now, online, result.orders());
            String say = GUARD.sanitizeText(result.say());
            reply(online, now, key, say.isEmpty() ? acted : say);
        }));
        ServerNet.sendSnapshot(player, id, false, "");
    }

    private static boolean requiresHire(Order order) {
        return switch (order.type()) {
            case GREET, THANKS, STATUS, CLARIFY -> false;
            default -> true;
        };
    }

    private static void reply(ServerPlayerEntity player, CompanionEntity c, String key, String line) {
        if (!line.isBlank()) {
            add(key, c.characterId().displayName + ": " + line);
            ServerNet.speak(player, c.characterId(), line);
        }
        ServerNet.sendSnapshot(player, c.characterId(), false, "");
    }

    private static String answer(ServerPlayerEntity player, CompanionEntity c, String intent) {
        CharacterId sibling = c.characterId().sibling();
        if (intent.equals("kembar") && !Services.config().twinEnabled) return "Sekarang cuma aku yang menemanimu.";
        return switch (intent) {
            case "halo" -> "Halo, " + player.getGameProfile().getName() + "!" + c.personality().suffix;
            case "status" -> {
                Situation s = Senses.scan(c, player);
                yield String.format("Darahku %.0f dari %.0f, lapar %d/20, mode %s. Musuh terdekat: %d. %s", c.getHealth(),
                        c.getMaxHealth(), c.hunger(), c.mode(), s.threats.size(),
                        c.note().isEmpty() ? "" : "Kendala: " + c.note() + ".");
            }
            case "kembar" -> {
                CompanionRegistry.Entry e = Services.registry().get(sibling);
                yield e == null ? sibling.displayName + " belum muncul di dunia ini."
                        : sibling.displayName + " terakhir di " + e.dimension() + " " + e.pos().toShortString() + ".";
            }
            case "totem" -> "Aku sudah diselamatkan totem " + (Services.database() == null ? 0
                    : Services.database().countEpisodes(c.characterId(), "totem")) + " kali.";
            case "armor" -> "Armor dan pedang netheriteku hanya kupakai saat bertarung.";
            case "nether" -> "Sekarang aku di " + c.getWorld().getRegistryKey().getValue().getPath() + ".";
            case "dagang" -> "Buka tab Dagang dan mendekatlah.";
            case "ransel" -> "Ranselku terisi " + c.usedSlots() + " dari 72 slot.";
            case "obor" -> "Aku membawa " + c.backpack().count(net.minecraft.item.Items.TORCH) + " obor.";
            case "skill" -> "Aku bisa menebang, menambang, menggali terowongan, bertani, memancing, merakit, "
                    + "melebur, bertarung, dan mengingat tempat.";
            case "maaf" -> apologize(player);
            default -> "Aku belum paham. Coba \"tebang 10 kayu\" atau \"buat kemah\", atau ajari aku: "
                    + "\"ajari: kerja = tebang 20 kayu\".";
        };
    }

    private static String apologize(ServerPlayerEntity player) {
        long now = player.getServerWorld().getTime();
        Long last = APOLOGIES.get(player.getUuidAsString());
        if (last != null && now - last >= 0 && now - last < 6000) return "Aku sudah dengar. Beri aku waktu.";
        APOLOGIES.put(player.getUuidAsString(), now);
        return "Aku mendengar permintaan maafmu. Kepercayaanku pulih lewat tindakan nyata dan konsistensi, bukan kata-kata saja.";
    }
}
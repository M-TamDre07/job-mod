package com.jobmod;

import com.jobmod.core.*;
import com.jobmod.core.CraftPlanner.Kind;
import com.jobmod.core.CraftPlanner.Recipe;
import com.jobmod.core.LlmProtocol.Provider;
import com.jobmod.core.Order.Type;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.net.InetSocketAddress;
import java.nio.file.Path;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class CompanionLogicTest {
    @TempDir Path dir;
    private static Order first(String s) { List<Order> o = CommandParser.parse(s); return o.isEmpty() ? null : o.get(0); }

    @Test void parsesEverydayIndonesian() {
        assertEquals(Type.FOLLOW, first("ikuti aku").type());
        assertEquals(Order.of(Type.CHOP, "", 10), first("tolong tebang pohon 10 dong"));
        assertEquals(Order.of(Type.MINE, "diamond", 5), first("cari berlian 5"));
        assertEquals("stone_pickaxe", first("buatkan pickaxe batu").target());
        assertEquals("torch", first("bikin 16 obor").target());
        assertEquals(Order.of(Type.SMELT, "iron", 8), first("lebur besi 8"));
        assertEquals(Type.FISH, first("ayo mancing").type());
        assertArrayEquals(new int[]{100, 64, -200}, first("pergi ke 100 64 -200").pos());
        assertEquals(Type.REMEMBER, first("ingat peti isi besi di sini").type());
        assertEquals(Type.RECALL, first("di mana peti besi?").type());
        assertEquals(2, CommandParser.parse("tebang pohon lalu buat pickaxe batu").size());
        assertEquals("penakut", first("jadi penakut dong").target());
    }

    @Test void talkIsNotACommand() {
        for (String s : List.of("jangan tebang pohon itu", "tadi aku buat rumah", "kamu bisa tambang apa?",
                "halo job", "di mana kembaranmu?", "aku mau makan roti")) assertTrue(CommandParser.parse(s).isEmpty(), s);
    }
    private static Recipe craft(String out, int n, boolean table, String... slots) {
        return new Recipe(out, n, Arrays.stream(slots).map(x -> List.of(x.split("\\|"))).toList(), table, false);
    }
    private static CraftPlanner planner() {
        Map<String, List<Recipe>> r = new HashMap<>();
        for (Recipe x : List.of(
                craft("oak_planks", 4, false, "oak_log"),
                craft("birch_planks", 4, false, "birch_log"),
                craft("stick", 4, false, "oak_planks|birch_planks", "oak_planks|birch_planks"),
                craft("crafting_table", 1, false, "oak_planks|birch_planks", "oak_planks|birch_planks",
                        "oak_planks|birch_planks", "oak_planks|birch_planks"),
                craft("furnace", 1, true, "cobblestone", "cobblestone", "cobblestone", "cobblestone", "cobblestone",
                        "cobblestone", "cobblestone", "cobblestone"),
                craft("iron_pickaxe", 1, true, "iron_ingot", "iron_ingot", "iron_ingot", "stick", "stick"),
                craft("iron_ingot", 9, false, "iron_block"),
                craft("iron_block", 1, true, "iron_ingot", "iron_ingot", "iron_ingot", "iron_ingot", "iron_ingot",
                        "iron_ingot", "iron_ingot", "iron_ingot", "iron_ingot"),
                new Recipe("iron_ingot", 1, List.of(List.of("raw_iron")), false, true))) {
            r.computeIfAbsent(x.output(), k -> new ArrayList<>()).add(x);
        }
        Set<String> raw = Set.of("oak_log", "birch_log", "cobblestone", "raw_iron", "coal");
        return new CraftPlanner(r, raw::contains);
    }
    @Test void plansWholeChainFromNothing() {
        var plan = planner().plan("iron_pickaxe", 1, Map.of(), false, false).orElseThrow();
        var gathered = new HashMap<String, Integer>();
        plan.steps().stream().filter(s -> s.kind() == Kind.GATHER).forEach(s -> gathered.merge(s.item(), s.amount(), Integer::sum));
        assertEquals(3, gathered.get("raw_iron")); assertEquals(8, gathered.get("cobblestone"));
        assertEquals(1, gathered.get("coal")); assertTrue(plan.needsTable() && plan.needsFurnace());
        assertEquals("iron_pickaxe", plan.steps().get(plan.steps().size() - 1).item());
    }
    @Test void usesWhatIsAlreadyInTheBackpack() {
        var plan = planner().plan("stick", 4, Map.of("birch_log", 1), false, false).orElseThrow();
        assertEquals(0, plan.gatherUnits()); assertEquals("birch_planks", plan.steps().get(0).item());
        assertTrue(planner().plan("elytra", 1, Map.of(), false, false).isEmpty());
    }
    @Test void safetyRefusesBuildingsAndLava() {
        assertNull(Safety.breakRefusal("iron_ore", List.of("stone"), List.of("stone")));
        assertNotNull(Safety.breakRefusal("oak_planks", List.of(), List.of()));
        assertNotNull(Safety.breakRefusal("stone", List.of("chest"), List.of()));
        assertNotNull(Safety.breakRefusal("stone", List.of(), List.of("lava")));
        assertTrue(Safety.valuable("diamond"));
        var c = new ModConfig(); c.protectedZones.add(new ModConfig.Zone("overworld", 0, 64, 0, 10));
        assertTrue(c.isProtected("overworld", 5, 70, -5)); assertFalse(c.isProtected("the_nether", 5, 70, -5));
    }
    @Test void situationRaisesAlerts() {
        var s = new Situation(); s.ownerNear = true; s.ownerHealth = 4;
        s.threats.add(new Situation.Seen("creeper", 0, 0, 0, 5, Situation.direction(0, -5)));
        var keys = s.alerts().stream().map(Situation.Alert::key).toList();
        assertTrue(keys.contains("creeper") && keys.contains("sekarat"));
        assertEquals("utara", s.threats.get(0).direction()); assertEquals("timur", Situation.direction(5, 0));
    }
    @Test void llmOutputIsFiltered() {
        var reply = LlmProtocol.reply("```json\n{\"say\":\"Siap\",\"actions\":[{\"type\":\"mine\",\"target\":\"diamond\",\"count\":9999},"
                + "{\"type\":\"unprotect\"},{\"type\":\"run_command\",\"target\":\"op\"},{\"type\":\"craft\",\"target\":\"a b;c\"}]}\n```");
        assertEquals("Siap", reply.say());
        assertEquals(List.of(Order.of(Type.MINE, "diamond", 256)), reply.orders());
        assertEquals("halo saja", LlmProtocol.reply("halo saja").say());
    }
    @Test void eachProviderRoundTripsAgainstAFakeServer() throws Exception {
        String answer = "{\\\"say\\\":\\\"ok\\\"}";
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        Map<String, String> seen = new HashMap<>();
        server.createContext("/", x -> {
            String path = x.getRequestURI().getPath();
            seen.put(path, String.valueOf(x.getRequestHeaders().getFirst("x-api-key"))
                    + x.getRequestHeaders().getFirst("Authorization") + x.getRequestHeaders().getFirst("x-goog-api-key"));
            String body = path.equals("/api/chat") ? "{\"message\":{\"content\":\"" + answer + "\"}}"
                    : path.equals("/v1/chat/completions") ? "{\"choices\":[{\"message\":{\"content\":\"" + answer + "\"}}]}"
                    : path.equals("/v1/messages") ? "{\"content\":[{\"type\":\"text\",\"text\":\"" + answer + "\"}]}"
                    : path.equals("/v1/audio/transcriptions") ? "{\"text\":\"ikuti aku\"}"
                    : "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"" + answer + "\"}]}}]}";
            x.sendResponseHeaders(200, body.length()); x.getResponseBody().write(body.getBytes()); x.close();
        });
        server.start();
        String url = "http://127.0.0.1:" + server.getAddress().getPort();
        try {
            for (Provider p : List.of(Provider.OLLAMA, Provider.OPENAI, Provider.GEMINI, Provider.CLAUDE))
                assertEquals("ok", LlmProtocol.ask(p, url, "m", "KUNCI", "s", "u").get().say(), p.name());
            assertTrue(seen.get("/v1/messages").startsWith("KUNCI"));
            assertTrue(seen.get("/v1/chat/completions").contains("Bearer KUNCI"));
            byte[] wav = VoiceProtocol.wav(new byte[320], 16000);
            assertEquals(364, wav.length);
            assertEquals("ikuti aku", VoiceProtocol.transcribe("openai", url, "m", "", wav).get());
        } finally { server.stop(0); }
    }
    @Test void configSurvivesSaveAndLoad() throws Exception {
        var c = new ModConfig();
        c.protectedZones.add(new ModConfig.Zone("overworld", 1, 2, 3, 4)); c.ollamaEnabled = true;
        c.clamp(); AtomicJsonStore.saveAtomic(dir.resolve("c.json"), c);
        var back = AtomicJsonStore.loadOrDefault(dir.resolve("c.json"), ModConfig.class, ModConfig::new);
        assertEquals("ollama", back.llmProvider); assertEquals(c.protectedZones, back.protectedZones);
    }
    @Test void longTermNotesAreSearchable() throws Exception {
        UUID player = UUID.randomUUID();
        try (var db = new MemoryDatabase(dir.resolve("n.db"))) {
            db.saveNote(player, new MemoryDatabase.Note("peti", "peti berisi iron_ingot x32", "overworld", 10, 64, 20));
            db.saveNote(player, new MemoryDatabase.Note("bahaya", "banyak skeleton di gua", "overworld", 0, 30, -90));
            assertEquals(10, db.searchNotes(player, "di mana peti besi", 3).get(0).x());
            assertEquals(-90, db.searchNotes(player, "gua skeleton", 3).get(0).z());
            assertTrue(db.searchNotes(UUID.randomUUID(), "peti", 3).isEmpty());
        }
    }
}
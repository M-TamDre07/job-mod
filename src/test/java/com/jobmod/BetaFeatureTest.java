package com.jobmod;

import com.jobmod.core.*;
import com.jobmod.core.Order.Type;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class BetaFeatureTest {
    @TempDir Path dir;
    private static Type type(String s) {
        List<Order> o = Understanding.interpret(s);
        return o.isEmpty() ? null : o.get(0).type();
    }
    @Test void newCommands() {
        assertEquals(Type.CAMP, type("buat kemah"));
        assertEquals(Type.PACK_CAMP, type("bongkar kemah"));
        assertEquals(Type.HORSE, type("cari kuda"));
        assertEquals(Type.HABIT, type("kebiasaanku"));
        assertEquals("kerja\ttebang 20 kayu", Understanding.interpret("ajari: kerja = tebang 20 kayu").get(0).target());
        assertEquals(Type.TEACH, type("kalau aku bilang lembur artinya cari besi 30"));
    }
    @Test void questionsProhibitionsAndInfoButtonsDoNothing() {
        for (String s : List.of("cara buat obor", "jangan bikin kemah", "gak usah cari kuda", "obor", "ransel",
                "armor", "totem", "nether", "dagang", "maaf")) assertTrue(Understanding.interpret(s).isEmpty(),
                s + " -> " + Understanding.interpret(s));
    }
    @Test void knowledgeAnswersOnlyWhatItKnows() {
        assertTrue(Knowledge.size() >= 40);
        assertTrue(Knowledge.answer("diamond ada di y berapa?").orElseThrow().contains("-59"));
        assertTrue(Knowledge.answer("gimana cara lawan creeper").orElseThrow().startsWith("Creeper"));
        assertTrue(Knowledge.answer("resep pickaxe apa?").orElseThrow().startsWith("Beliung"));
        assertTrue(Knowledge.answer("siapa presiden sekarang?").isEmpty());
        assertTrue(Knowledge.answer("kamu suka apa?").isEmpty());
    }
    @Test void campShapeAndLimiter() {
        assertEquals(14, CampPlan.cover().size());
        Set<String> unique = new HashSet<>();
        CampPlan.cover().forEach(o -> assertTrue(unique.add(Arrays.toString(o))));
        assertFalse(unique.contains(Arrays.toString(CampPlan.CAMPFIRE)));
        var limiter = new RateLimiter(2, 1);
        assertTrue(limiter.allow("a", 0)); assertTrue(limiter.allow("a", 0));
        assertFalse(limiter.allow("a", 10)); assertTrue(limiter.allow("b", 10));
        assertTrue(limiter.allow("a", 1100));
    }
    @Test void teachingHabitsAndSkillMerge() throws Exception {
        UUID player = UUID.randomUUID();
        try (var db = new MemoryDatabase(dir.resolve("b.db"))) {
            db.saveAlias(player, "kerja", "tebang 20 kayu");
            db.saveAlias(player, "kerja", "cari besi 5");
            assertEquals("cari besi 5", db.alias(player, "kerja"));
            assertNull(db.alias(UUID.randomUUID(), "kerja"));
            for (int i = 0; i < 4; i++) db.observe(player, "MINING_Y", "menambang iron_ore di sekitar Y 16");
            assertTrue(db.habits(player, 3).isEmpty());
            db.observe(player, "MINING_Y", "menambang iron_ore di sekitar Y 16");
            assertTrue(db.habits(player, 3).get(0).contains("5 kali"));
            db.addSkillResult(CharacterId.TASKA, "mining", true, 250);
            db.addSkillResult(CharacterId.JOB, "mining", true, 10);
            db.mergeSkills(CharacterId.TASKA, CharacterId.JOB);
            assertEquals(250, db.skills(CharacterId.JOB).get(0).xp);
            assertTrue(db.skills(CharacterId.TASKA).isEmpty());
        }
    }
}
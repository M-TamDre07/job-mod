package com.jobmod;

import com.jobmod.core.*;
import com.jobmod.core.EncounterProbabilityManager.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import java.util.Random;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class CoreTest {
    @TempDir Path dir;
    private double rate(DimensionKind d, OverworldZone z, EncounterType wanted) {
        var m = new EncounterProbabilityManager(); var c = new ModConfig(); var r = new Random(7);
        // Peluang encounter sengaja acak di config server; tes statistik memakai fixture tetap.
        c.overworldSingle = 64;
        c.wildernessPair = 10;
        c.campsitePair = 25;
        c.villagePair = 32;
        c.netherOverall = 25;
        c.endOverall = 10;
        c.netherEndPairShare = 30;
        c.clamp();
        int hit = 0, n = 200_000;
        for (int i = 0; i < n; i++) if (m.rollEncounter(c, d, z, r) == wanted) hit++;
        return (double) hit / n;
    }
    @Test void encounterRatesMatchSpec() {
        assertEquals(0.10, rate(DimensionKind.OVERWORLD, OverworldZone.WILDERNESS, EncounterType.BOTH_TWINS), 0.01);
        assertEquals(0.32, rate(DimensionKind.OVERWORLD, OverworldZone.VILLAGE, EncounterType.BOTH_TWINS), 0.01);
        assertEquals(0.75, rate(DimensionKind.NETHER, OverworldZone.WILDERNESS, EncounterType.NONE), 0.01);
        assertEquals(0.90, rate(DimensionKind.THE_END, OverworldZone.WILDERNESS, EncounterType.NONE), 0.01);
    }
    @Test void serverSpawnProbabilitiesAreClampedWithoutClientControls() {
        var c = new ModConfig();
        c.overworldSingle = 130;
        c.villagePair = 90;
        c.clamp();
        assertEquals(100, c.overworldSingle);
        assertEquals(0, c.villagePair);
        assertTrue(c.hireCostEmeralds >= 1);
        assertTrue(c.hireDurationDays >= 1);
    }
    @Test void databasePersistsSkillsMemoryAndTrust() throws Exception {
        Path file = dir.resolve("m.db"); UUID player = UUID.randomUUID();
        try (var db = new MemoryDatabase(file)) {
            for (int i = 0; i < 15; i++) db.addSkillResult(CharacterId.JOB, "mining", true, 10);
            db.addSkillResult(CharacterId.JOB, "mining", false, 0);
            db.recordEpisode(CharacterId.JOB, "totem", "hidup lagi", "overworld", 1, 2, 3, true, 5);
            db.recordPreference(player, "gift.food.apple", 1, 10);
            db.recordPreference(player, "gift.food.apple", 1, 11);
            db.recordPreference(player, "activity.mining", 1, 12);
            for (int i = 0; i < 4; i++) db.adjustTrust(player, -10, "dipukul", 1);
        }
        try (var db = new MemoryDatabase(file)) {
            var s = db.skills(CharacterId.JOB).get(0);
            assertEquals(150, s.xp); assertEquals(2, s.level); assertEquals(1, s.failure);
            assertTrue(db.skills(CharacterId.TASKA).isEmpty());
            assertEquals(1, db.countEpisodes(CharacterId.JOB, "totem"));
            assertEquals("hidup lagi", db.episodes(CharacterId.JOB, 10).get(0).summary);
            var relation = db.relation(player);
            assertEquals("HOSTILE", relation.state);
            assertEquals(2, relation.preferences.get("gift.food.apple"));
            assertTrue(relation.likes.contains("gift.food.apple"));
            assertEquals(1, relation.preferences.get("activity.mining"));
        }
    }
    @Test void tradesFollowRelationship() {
        assertTrue(Trades.offersFor("HOSTILE").isEmpty());
        assertEquals(2, Trades.offersFor("NEUTRAL").get(0).giveCount);
        assertEquals(1, Trades.offersFor("FRIEND").get(0).giveCount);
    }
    @Test void indonesianIntentsAndInputGuard() {
        assertEquals("kembar", Intents.of("di mana kembaranmu?"));
        assertEquals("ransel", Intents.of("lihat ransell dong"));
        assertEquals("unknown", Intents.of("xyzzy"));
        assertFalse(new PromptSecurityGuard().isInputSafe("drop table social_memory"));
    }
}
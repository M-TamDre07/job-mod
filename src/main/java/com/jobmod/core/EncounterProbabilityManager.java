package com.jobmod.core;

import java.util.Random;

/** Versi Gemini, diubah agar membaca ModConfig sehingga bisa diatur dari GUI. */
public final class EncounterProbabilityManager {
    public enum DimensionKind { OVERWORLD, NETHER, THE_END }
    public enum OverworldZone { WILDERNESS, CAMPSITE, VILLAGE }
    public enum EncounterType { NONE, SINGLE_JOB, SINGLE_TASKA, BOTH_TWINS }

    public EncounterType rollEncounter(ModConfig c, DimensionKind dimension, OverworldZone zone, Random rng) {
        double r = rng.nextDouble() * 100;
        if (dimension == DimensionKind.OVERWORLD) {
            int pair = switch (zone) {
                case WILDERNESS -> c.wildernessPair;
                case CAMPSITE -> c.campsitePair;
                case VILLAGE -> c.villagePair;
            };
            if (r < c.overworldSingle) return pickSingle(rng);
            return r < c.overworldSingle + pair ? EncounterType.BOTH_TWINS : EncounterType.NONE;
        }
        int overall = dimension == DimensionKind.NETHER ? c.netherOverall : c.endOverall;
        if (r >= overall) return EncounterType.NONE;
        return rng.nextDouble() * 100 < c.netherEndPairShare ? EncounterType.BOTH_TWINS : pickSingle(rng);
    }

    private EncounterType pickSingle(Random rng) {
        return rng.nextBoolean() ? EncounterType.SINGLE_JOB : EncounterType.SINGLE_TASKA;
    }

    public boolean includes(EncounterType type, CharacterId id) {
        if (type == EncounterType.BOTH_TWINS) return true;
        return (type == EncounterType.SINGLE_JOB && id == CharacterId.JOB)
                || (type == EncounterType.SINGLE_TASKA && id == CharacterId.TASKA);
    }
}
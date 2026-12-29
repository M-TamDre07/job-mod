package com.jobmod.core;

import java.util.Locale;

/** Sifat memengaruhi cara bicara dan kapan mundur, tidak pernah mengurangi kemampuan kerja. */
public enum Personality {
    RAMAH(0.35, "hangat dan suportif", ""),
    PATUH(0.30, "sangat patuh, sopan, dan ringkas", " Siap."),
    PENAKUT(0.60, "penakut, waspada, sering khawatir", " Hati-hati, ya..."),
    AGRESIF(0.20, "berani, blak-blakan, suka bertarung", " Gas!"),
    SARKASTIK(0.35, "sarkastik ringan tanpa menghina", " Seperti biasa, aku yang repot."),
    SANTAI(0.35, "santai dan suka bercanda", " Santai saja.");
    public final double retreatAt;
    public final String prompt;
    public final String suffix;
    Personality(double retreatAt, String prompt, String suffix) {
        this.retreatAt = retreatAt; this.prompt = prompt; this.suffix = suffix;
    }
    public String key() { return name().toLowerCase(Locale.ROOT); }
    public static Personality parse(String s) {
        for (Personality p : values()) if (p.key().equalsIgnoreCase(s)) return p;
        return RAMAH;
    }
}

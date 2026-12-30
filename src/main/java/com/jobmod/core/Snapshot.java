package com.jobmod.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;

/** Hanya data tampilan yang aman dikirim ke klien. Konfigurasi spawn privat tidak ikut diserialisasi. */
public final class Snapshot {
    public boolean open;
    public String notice = "";
    public String character = "job";
    public Companion companion = new Companion();
    public Relation relation = new Relation();
    public List<Skill> skills = new ArrayList<>();
    public List<Memory> memories = new ArrayList<>();
    public List<String> chat = new ArrayList<>();
    public List<Offer> offers = new ArrayList<>();
    public ClientConfig config;
    public boolean llmEnabled;
    public boolean llmBusy;
    public boolean twin;

    public static final class ClientConfig {
        public int hireCostEmeralds;
        public int hireDurationDays;
        public int maxHireDays;
        public boolean naturalSpawn;
        public String llmProvider = "off";
        public boolean cloudConsent;
        public boolean onlineKnowledgeEnabled;
        public boolean autoCamp;
        public boolean twinEnabled;
    }

    public static final class Companion {
        public boolean exists, loaded, mine, near, combat, hired, leaving;
        public String owner = "", dimension = "", mode = "", note = "";
        public float health, maxHealth;
        public int x, y, z, usedSlots, totems, hunger;
        public int hireCostEmeralds = 1, hireDurationDays = 1;
        public long hireTicksRemaining;
        public String activity = "";
    }
    public static final class Relation {
        public double trust = 50, familiarity = 0;
        public String state = "NEUTRAL";
        public Map<String, Integer> preferences = new LinkedHashMap<>();
        public List<String> likes = new ArrayList<>();
        public List<String> dislikes = new ArrayList<>();
    }
    public static final class Skill { public String id; public int level, xp, success, failure; }
    public static final class Memory { public String type, summary; public boolean success; public long tick; }
    public static final class Offer { public String id, giveItem, getItem; public int giveCount, getCount; }
}

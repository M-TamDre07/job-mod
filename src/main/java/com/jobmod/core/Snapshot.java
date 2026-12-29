package com.jobmod.core;

import java.util.ArrayList;
import java.util.List;

/** Data yang dikirim server ke layar GUI (sebagai JSON). Hanya berisi nilai nyata dari server. */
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
    public ModConfig config;
    public boolean llmEnabled;
    public boolean llmBusy;
    public boolean twin;
    public static final class Companion {
        public boolean exists, loaded, mine, near, combat;
        public String owner = "", dimension = "", mode = "", note = "";
        public float health, maxHealth;
        public int x, y, z, usedSlots, totems, hunger;
        public String activity = "";
    }
    public static final class Relation { public double trust = 50, familiarity = 0; public String state = "NEUTRAL"; }
    public static final class Skill { public String id; public int level, xp, success, failure; }
    public static final class Memory { public String type, summary; public boolean success; public long tick; }
    public static final class Offer { public String id, giveItem, getItem; public int giveCount, getCount; }
}

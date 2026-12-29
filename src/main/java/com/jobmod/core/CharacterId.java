package com.jobmod.core;

public enum CharacterId {
    JOB("Job"), TASKA("Taska");

    public final String displayName;

    CharacterId(String displayName) { this.displayName = displayName; }
    public String key() { return name().toLowerCase(java.util.Locale.ROOT); }
    public CharacterId sibling() { return this == JOB ? TASKA : JOB; }
    public static CharacterId parse(String s) { return "taska".equalsIgnoreCase(s) ? TASKA : JOB; }
}
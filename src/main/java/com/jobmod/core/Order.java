package com.jobmod.core;

/** Satu perintah terstruktur. Dibuat oleh parser lokal atau LLM; hanya tipe di sini yang bisa dijalankan. */
public record Order(Type type, String target, int count, int[] pos) {
    public enum Type {
        STOP, FOLLOW, STAY, WANDER, COME, GOTO, CHOP, FARM, TORCH, COLLECT, MINE, STRIP_MINE, FISH,
        CRAFT, SMELT, DEFEND, REMEMBER, RECALL, PROTECT, UNPROTECT, PERSONA,
        CAMP, PACK_CAMP, HORSE, STATUS, GREET, THANKS, CLARIFY, TEACH, HABIT
    }
    public static Order of(Type type) { return new Order(type, "", 0, null); }
    public static Order of(Type type, String target, int count) { return new Order(type, target, count, null); }
}

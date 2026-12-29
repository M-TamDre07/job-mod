package com.jobmod.core;

import java.util.ArrayList;
import java.util.List;

public final class Trades {
    private record Base(String id, String give, int giveCount, String get, int getCount) {}
    private static final List<Base> ALL = List.of(
            new Base("bread", "minecraft:emerald", 2, "minecraft:bread", 8),
            new Base("torch", "minecraft:emerald", 2, "minecraft:torch", 32),
            new Base("apple", "minecraft:emerald", 6, "minecraft:golden_apple", 1),
            new Base("logs", "minecraft:oak_log", 16, "minecraft:emerald", 1));
    private Trades() {}
    /** HOSTILE: tidak ada tawaran. FRIEND: harga emerald lebih murah 1. */
    public static List<Snapshot.Offer> offersFor(String relationState) {
        List<Snapshot.Offer> out = new ArrayList<>();
        if ("HOSTILE".equals(relationState)) return out;
        for (Base b : ALL) {
            Snapshot.Offer o = new Snapshot.Offer();
            o.id = b.id; o.giveItem = b.give; o.getItem = b.get; o.getCount = b.getCount;
            boolean discount = "FRIEND".equals(relationState) && b.give.endsWith("emerald") && b.giveCount > 1;
            o.giveCount = b.giveCount - (discount ? 1 : 0);
            out.add(o);
        }
        return out;
    }
}

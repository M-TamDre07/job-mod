package com.jobmod.core;

import java.util.UUID;

/** Perhitungan kontrak sewa berdasarkan tick dunia Minecraft, bukan jam komputer. */
public final class HireContract {
    public static final long TICKS_PER_MINECRAFT_DAY = 24_000L;

    private HireContract() {}

    public static long daysToTicks(int days) {
        return Math.max(1, Math.min(30, days)) * TICKS_PER_MINECRAFT_DAY;
    }

    /** Memperpanjang dari waktu kedaluwarsa saat ini, dengan batas maksimum dari sekarang. */
    public static long extendExpiry(long now, long currentExpiry, int days, int maxDays) {
        long duration = daysToTicks(days);
        long cap = safeAdd(now, daysToTicks(maxDays));
        long base = Math.max(now, currentExpiry);
        return Math.min(safeAdd(base, duration), cap);
    }

    public static boolean active(UUID owner, long expiresAt, long now) {
        return owner != null && expiresAt > now;
    }

    private static long safeAdd(long a, long b) {
        if (Long.MAX_VALUE - a < b) return Long.MAX_VALUE;
        return a + b;
    }
}

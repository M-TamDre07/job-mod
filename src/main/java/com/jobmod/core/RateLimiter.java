package com.jobmod.core;

import java.util.HashMap;
import java.util.Map;

/** Token bucket per kunci, untuk menolak banjir paket atau obrolan. */
public final class RateLimiter {
    private final double capacity, perSecond;
    private final Map<String, double[]> buckets = new HashMap<>();
    public RateLimiter(double capacity, double perSecond) { this.capacity = capacity; this.perSecond = perSecond; }
    public boolean allow(String key, long nowMillis) {
        double[] b = buckets.computeIfAbsent(key, k -> new double[]{capacity, nowMillis});
        b[0] = Math.min(capacity, b[0] + Math.max(0, nowMillis - b[1]) / 1000.0 * perSecond);
        b[1] = nowMillis;
        if (b[0] < 1) return false;
        b[0] -= 1;
        return true;
    }
    public void clear() { buckets.clear(); }
}
package com.jobmod.core;

/**
 * Defensive response policy. This class never selects an attack action; it only
 * decides whether work should continue, the owner should be warned, or the
 * companion should disengage and move toward a known player.
 */
public final class ThreatAssessment {
    public enum Response {
        CONTINUE, WARN_OWNER, RETREAT_TO_OWNER, HOLD_POSITION
    }

    public record Observation(
            int hostileCount,
            int closestHostileDistance,
            double companionHealthRatio,
            boolean lavaNearby,
            boolean companionBurning,
            boolean ownerNearby,
            double ownerHealthRatio,
            boolean ownerBurning,
            boolean routeToOwnerAvailable
    ) {
        public Observation {
            hostileCount = Math.max(0, hostileCount);
            closestHostileDistance = Math.max(0, closestHostileDistance);
            companionHealthRatio = ratio(companionHealthRatio);
            ownerHealthRatio = ratio(ownerHealthRatio);
        }
    }

    public record Decision(Response response, String reason) {}

    private ThreatAssessment() {}

    public static Decision evaluate(Observation o) {
        if (o == null) return new Decision(Response.HOLD_POSITION, "data lingkungan belum tersedia");

        boolean immediateHazard = o.lavaNearby() || o.companionBurning();
        boolean criticallyWeak = o.companionHealthRatio() <= 0.25;
        boolean severePressure = o.hostileCount() >= 6
                || (o.hostileCount() >= 4 && o.closestHostileDistance() <= 6)
                || (o.closestHostileDistance() <= 4 && o.companionHealthRatio() <= 0.55);

        if (immediateHazard || criticallyWeak || severePressure) {
            if (o.ownerNearby() && o.routeToOwnerAvailable()) {
                String reason = immediateHazard ? "bahaya lingkungan terlalu dekat"
                        : criticallyWeak ? "kondisi karakter terlalu lemah"
                        : "tekanan ancaman di sekitar terlalu tinggi";
                return new Decision(Response.RETREAT_TO_OWNER, reason);
            }
            return new Decision(Response.HOLD_POSITION,
                    immediateHazard ? "bahaya lingkungan dan belum ada jalur aman ke pemilik"
                            : "kondisi tidak aman dan belum ada jalur aman ke pemilik");
        }

        if (o.ownerNearby() && (o.ownerBurning() || o.ownerHealthRatio() <= 0.30)) {
            return new Decision(Response.WARN_OWNER, "pemilik membutuhkan perhatian");
        }
        if (o.hostileCount() >= 3 || o.closestHostileDistance() <= 8) {
            return new Decision(Response.WARN_OWNER, "ada ancaman yang perlu dipantau");
        }
        return new Decision(Response.CONTINUE, "");
    }

    private static double ratio(double value) {
        if (Double.isNaN(value) || Double.isInfinite(value)) return 0.0;
        return Math.max(0.0, Math.min(1.0, value));
    }
}

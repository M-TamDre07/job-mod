package com.jobmod;

import com.jobmod.core.ThreatAssessment;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ThreatAssessmentTest {
    private ThreatAssessment.Observation normal() {
        return new ThreatAssessment.Observation(0, 999, 1.0, false, false,
                true, 1.0, false, true);
    }

    @Test
    void safeSituationDoesNotInterruptWork() {
        assertEquals(ThreatAssessment.Response.CONTINUE,
                ThreatAssessment.evaluate(normal()).response());
    }

    @Test
    void nearbyHazardTriggersDisengagementTowardOwnerWhenAvailable() {
        var n = normal();
        var o = new ThreatAssessment.Observation(n.hostileCount(), n.closestHostileDistance(),
                n.companionHealthRatio(), true, false, true, 1.0, false, true);
        assertEquals(ThreatAssessment.Response.RETREAT_TO_OWNER,
                ThreatAssessment.evaluate(o).response());
    }

    @Test
    void criticalHealthWithoutSafeRouteStopsWorkInsteadOfForcingMovement() {
        var o = new ThreatAssessment.Observation(0, 999, 0.15, false, false,
                false, 1.0, false, false);
        assertEquals(ThreatAssessment.Response.HOLD_POSITION,
                ThreatAssessment.evaluate(o).response());
    }

    @Test
    void largeNearbyThreatGroupTriggersSafeDisengagement() {
        var o = new ThreatAssessment.Observation(6, 5, 0.8, false, false,
                true, 1.0, false, true);
        assertEquals(ThreatAssessment.Response.RETREAT_TO_OWNER,
                ThreatAssessment.evaluate(o).response());
    }

    @Test
    void ownerEmergencyTriggersWarningRatherThanAnUnrequestedAction() {
        var n = normal();
        var o = new ThreatAssessment.Observation(0, 999, 1.0, false, false,
                true, 0.2, true, true);
        assertEquals(ThreatAssessment.Response.WARN_OWNER,
                ThreatAssessment.evaluate(o).response());
    }

    @Test
    void moderateThreatTriggersWarningButNotForcedRetreat() {
        var o = new ThreatAssessment.Observation(2, 7, 1.0, false, false,
                true, 1.0, false, true);
        assertEquals(ThreatAssessment.Response.WARN_OWNER,
                ThreatAssessment.evaluate(o).response());
    }
}

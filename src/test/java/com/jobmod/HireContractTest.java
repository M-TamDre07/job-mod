package com.jobmod;

import com.jobmod.core.HireContract;
import org.junit.jupiter.api.Test;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class HireContractTest {
    @Test void oneMinecraftDayIsTwentyFourThousandTicks() {
        assertEquals(24_000L, HireContract.daysToTicks(1));
        assertEquals(168_000L, HireContract.daysToTicks(7));
    }

    @Test void renewalsExtendFromCurrentExpiryButRespectMaximum() {
        long now = 1_000L;
        assertEquals(25_000L, HireContract.extendExpiry(now, 0, 1, 7));
        assertEquals(49_000L, HireContract.extendExpiry(now, 25_000L, 1, 7));
        assertEquals(169_000L, HireContract.extendExpiry(now, 145_000L, 1, 7));
        assertEquals(169_000L, HireContract.extendExpiry(now, 169_000L, 1, 7));
    }

    @Test void contractIsInactiveWithoutOwnerOrAfterExpiry() {
        UUID owner = UUID.randomUUID();
        assertTrue(HireContract.active(owner, 100, 99));
        assertFalse(HireContract.active(owner, 100, 100));
        assertFalse(HireContract.active(null, 100, 99));
    }
}

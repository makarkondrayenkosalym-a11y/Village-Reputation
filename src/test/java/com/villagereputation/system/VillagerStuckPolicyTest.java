package com.villagereputation.system;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class VillagerStuckPolicyTest {
    @Test
    void idleAndNormalResidentActionsAreNotStuck() {
        assertFalse(VillagerStuckPolicy.shouldTrack(false, false, false, false, false, false, false, false));
        assertFalse(VillagerStuckPolicy.shouldTrack(true, true, false, false, false, false, false, false));
        assertFalse(VillagerStuckPolicy.shouldTrack(true, false, true, false, false, false, false, false));
        assertFalse(VillagerStuckPolicy.shouldTrack(true, false, false, true, false, false, false, false));
        assertFalse(VillagerStuckPolicy.shouldTrack(true, false, false, false, true, false, false, false));
        assertFalse(VillagerStuckPolicy.shouldTrack(true, false, false, false, false, true, false, false));
        assertFalse(VillagerStuckPolicy.shouldTrack(true, false, false, false, false, false, true, false));
        assertFalse(VillagerStuckPolicy.shouldTrack(true, false, false, false, false, false, false, true));
    }

    @Test
    void onlyLongUninterruptedNoProgressCanTriggerTeleport() {
        assertFalse(VillagerStuckPolicy.shouldTeleport(2399, 0, 0, true));
        assertTrue(VillagerStuckPolicy.shouldTeleport(2400, 0, 0, true));
        assertFalse(VillagerStuckPolicy.shouldTeleport(9000, 0, 10_000, true));
        assertFalse(VillagerStuckPolicy.shouldTeleport(9000, 0, 0, false));
        assertEquals(2_400L, VillagerStuckPolicy.STUCK_TIMEOUT_TICKS);
        assertEquals(6_000L, VillagerStuckPolicy.TELEPORT_COOLDOWN_TICKS);
    }

    @Test
    void genuineMovementResetsTheStallObservation() {
        assertTrue(VillagerStuckPolicy.hasMoved(1, 2, 3, 1.6, 2, 3));
        assertFalse(VillagerStuckPolicy.hasMoved(1, 2, 3, 1.2, 2, 3));
    }
}

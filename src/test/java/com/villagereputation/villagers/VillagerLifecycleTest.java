package com.villagereputation.villagers;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class VillagerLifecycleTest {
    @Test
    void oneAgeYearTakesTwentyMinecraftDays() {
        assertEquals(480_000L, VillagerLifecycle.TICKS_PER_YEAR);
        assertEquals(0, VillagerLifecycle.yearsElapsed(479_999L));
        assertEquals(1, VillagerLifecycle.yearsElapsed(480_000L));
        assertEquals(2, VillagerLifecycle.yearsElapsed(960_000L));
    }

    @Test
    void elapsedTimeIsClampedAndNeverMovesAgeBackwards() {
        assertEquals(0, VillagerLifecycle.yearsElapsed(-1L));
        assertEquals(150, VillagerLifecycle.yearsElapsed(480_000L * 200L));
    }
}

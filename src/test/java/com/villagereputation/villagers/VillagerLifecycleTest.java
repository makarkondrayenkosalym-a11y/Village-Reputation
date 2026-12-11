package com.villagereputation.villagers;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class VillagerLifecycleTest {
    @Test
    void childReachesModAdultAgeInThirtySixMinecraftDays() {
        assertEquals(48_000L, VillagerLifecycle.CHILD_TICKS_PER_YEAR);
        assertEquals(18, VillagerLifecycle.advanceAge(0, 48_000L * 18L).age());
        assertEquals(18, VillagerLifecycle.advanceAge(1, 48_000L * 17L).age());
    }

    @Test
    void adultAgingRemainsAtOneYearPerTwentyMinecraftDays() {
        assertEquals(480_000L, VillagerLifecycle.TICKS_PER_YEAR);
        assertEquals(18, VillagerLifecycle.advanceAge(18, 479_999L).age());
        assertEquals(19, VillagerLifecycle.advanceAge(18, 480_000L).age());
        assertEquals(20, VillagerLifecycle.advanceAge(18, 960_000L).age());
    }

    @Test
    void transitionToAdulthoodCarriesRemainingTimeIntoAdultScale() {
        VillagerLifecycle.AgeProgress progress =
                VillagerLifecycle.advanceAge(16, 5L * 24_000L);
        assertEquals(18, progress.age());
        assertEquals(24_000L, progress.remainingTicks());
    }

    @Test
    void elapsedTimeIsClampedAndNeverMovesAgeBackwards() {
        assertEquals(0, VillagerLifecycle.yearsElapsed(-1L));
        assertEquals(150, VillagerLifecycle.yearsElapsed(480_000L * 200L));
        assertEquals(18, VillagerLifecycle.advanceAge(18, -1L).age());
    }
}

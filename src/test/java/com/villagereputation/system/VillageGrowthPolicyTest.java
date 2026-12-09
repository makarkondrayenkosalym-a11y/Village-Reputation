package com.villagereputation.system;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class VillageGrowthPolicyTest {
    @Test
    void standardAndLargeVillagesHaveSettlementSizedTargets() {
        assertEquals(24, VillageGrowthPolicy.targetPopulation(false));
        assertEquals(30, VillageGrowthPolicy.targetPopulation(true));
    }

    @Test
    void villageGetsAboutOneGuardPerFourResidentsRoundedUp() {
        assertEquals(0, VillageGrowthPolicy.desiredGuards(0));
        assertEquals(1, VillageGrowthPolicy.desiredGuards(1));
        assertEquals(1, VillageGrowthPolicy.desiredGuards(4));
        assertEquals(2, VillageGrowthPolicy.desiredGuards(5));
        assertEquals(5, VillageGrowthPolicy.desiredGuards(20));
        assertEquals(6, VillageGrowthPolicy.desiredGuards(24));
        assertEquals(8, VillageGrowthPolicy.desiredGuards(30));
    }

    @Test
    void guardCountIsCappedForVeryLargePopulations() {
        assertEquals(8, VillageGrowthPolicy.desiredGuards(100));
    }

    @Test
    void growthRunsSeveralTimesPerMinecraftDayWithoutLargeSingleTickBursts() {
        assertEquals(6_000L, VillageGrowthPolicy.RESIDENT_CHECK_INTERVAL_TICKS);
        assertEquals(3, VillageGrowthPolicy.MAX_RESIDENTS_PER_CHECK);
    }
}

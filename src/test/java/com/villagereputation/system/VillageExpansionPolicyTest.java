package com.villagereputation.system;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class VillageExpansionPolicyTest {
    @Test
    void expansionRunsEveryTwoMinecraftDaysAndAllowsLongTermGrowth() {
        assertEquals(48_000L, VillageExpansionPolicy.EXPANSION_INTERVAL_TICKS);
        assertEquals(80, VillageExpansionPolicy.MAX_ADDITIONAL_BUILDINGS);
    }

    @Test
    void tenExpansionSlotsIncludeSixHomesTwoWorkplacesAndTwoLandmarks() {
        int houses = 0;
        int workplaces = 0;
        int landmarks = 0;
        for (int index = 0; index < 10; index++) {
            switch (VillageExpansionPolicy.planForBuilding(index)) {
                case HOUSE -> houses++;
                case WORKPLACE -> workplaces++;
                case LANDMARK -> landmarks++;
            }
        }
        assertEquals(6, houses);
        assertEquals(2, workplaces);
        assertEquals(2, landmarks);
    }

    @Test
    void landmarksAlternateBetweenFountainAndHayStack() {
        assertEquals(VillageExpansionPolicy.Landmark.FOUNTAIN,
                VillageExpansionPolicy.landmarkForBuilding(4));
        assertEquals(VillageExpansionPolicy.Landmark.HAY_STACK,
                VillageExpansionPolicy.landmarkForBuilding(9));
        assertEquals(VillageExpansionPolicy.Landmark.FOUNTAIN,
                VillageExpansionPolicy.landmarkForBuilding(14));
    }

    @Test
    void negativeIndexesRemainDeterministic() {
        assertEquals(VillageExpansionPolicy.planForBuilding(4),
                VillageExpansionPolicy.planForBuilding(-1));
    }
}

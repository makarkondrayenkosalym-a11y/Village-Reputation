package com.villagereputation.system;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class VillageHerdPolicyTest {
    @Test
    void starterSheepAreCreatedOnlyOnceWhenNoSheepExist() {
        assertTrue(VillageHerdPolicy.shouldSpawnStarterSheep(0, false));
        assertFalse(VillageHerdPolicy.shouldSpawnStarterSheep(1, false));
        assertFalse(VillageHerdPolicy.shouldSpawnStarterSheep(0, true));
        assertEquals(2, VillageHerdPolicy.STARTER_SHEEP);
    }

    @Test
    void shepherdRetriesPenPlacementOftenEnoughToFindAUsablePatch() {
        assertEquals(160, VillageHerdPolicy.PEN_SEARCH_ATTEMPTS);
        assertEquals(200L, VillageHerdPolicy.PEN_SEARCH_INTERVAL_TICKS);
    }

    @Test
    void breedingRequiresTwoAdultsFoodAndRoomUnderTheCap() {
        assertFalse(VillageHerdPolicy.canBreed(1, VillageHerdPolicy.MAX_SHEEP, 8));
        assertFalse(VillageHerdPolicy.canBreed(8, VillageHerdPolicy.MAX_SHEEP, 8));
        assertFalse(VillageHerdPolicy.canBreed(2, VillageHerdPolicy.MAX_SHEEP, 1));
        assertTrue(VillageHerdPolicy.canBreed(2, VillageHerdPolicy.MAX_SHEEP, 2));
        assertEquals(8, VillageHerdPolicy.MAX_SHEEP);
        assertEquals(4, VillageHerdPolicy.MAX_COWS);
        assertEquals(12_000L, VillageHerdPolicy.BREED_INTERVAL_TICKS);
    }

    @Test
    void depositsNeverExceedTheExistingVillageStockLimit() {
        assertEquals(3, VillageHerdPolicy.acceptedResourceAmount(10, 3));
        assertEquals(0, VillageHerdPolicy.acceptedResourceAmount(
                VillageEconomyPolicy.MAX_STOCK_PER_ITEM, 3));
        assertEquals(2, VillageHerdPolicy.acceptedResourceAmount(
                VillageEconomyPolicy.MAX_STOCK_PER_ITEM - 2, 9));
    }
}

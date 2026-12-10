package com.villagereputation.quests;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class VillageQuestDifficultyTest {
    @Test
    void reputationUnlocksFiveDifficultyBands() {
        assertEquals(0, VillageQuestDifficulty.tierFor(0));
        assertEquals(0, VillageQuestDifficulty.tierFor(29));
        assertEquals(1, VillageQuestDifficulty.tierFor(30));
        assertEquals(2, VillageQuestDifficulty.tierFor(60));
        assertEquals(3, VillageQuestDifficulty.tierFor(80));
        assertEquals(4, VillageQuestDifficulty.tierFor(90));
        assertEquals(4, VillageQuestDifficulty.tierFor(100));
        assertEquals(4, VillageQuestDifficulty.tierFor(150));
    }

    @Test
    void everyTierOffersManyDifferentMaterialAndFoodContracts() {
        for (int reputation : new int[]{0, 30, 60, 80, 90}) {
            VillageQuestDifficulty.Contract[] contracts = VillageQuestDifficulty.contractsFor(reputation);
            assertEquals(10, contracts.length);
            assertEquals(10, VillageQuestDifficulty.contractCount(reputation));
            assertTrue(java.util.Arrays.stream(contracts)
                    .map(VillageQuestDifficulty.Contract::itemId).distinct().count() >= 8);
            for (VillageQuestDifficulty.Contract contract : contracts) {
                assertNotNull(contract.category());
                assertFalse(contract.category().isBlank());
                assertTrue(contract.amount() > 0);
                assertTrue(contract.rewardAmount() > 0);
                assertTrue(contract.reputationReward() > 0);
                assertTrue(contract.itemId().startsWith("minecraft:"));
                assertTrue(contract.rewardItemId().startsWith("minecraft:"));
            }
        }
    }

    @Test
    void midgameIncludesTheRequestedBulkPorkForDiamondsContract() {
        boolean found = java.util.Arrays.stream(VillageQuestDifficulty.contractsFor(60))
                .anyMatch(contract -> contract.itemId().equals("minecraft:cooked_porkchop")
                        && contract.amount() == 30
                        && contract.rewardItemId().equals("minecraft:diamond")
                        && contract.rewardAmount() == 2);
        assertTrue(found, "Reputation 60+ should unlock 30 cooked porkchops for 2 diamonds");
    }

    @Test
    void advancedTiersOfferMoreValuableRewardsAndBiggerOrders() {
        int entryMaximum = java.util.Arrays.stream(VillageQuestDifficulty.contractsFor(0))
                .mapToInt(VillageQuestDifficulty.Contract::amount).max().orElse(0);
        int advancedMaximum = java.util.Arrays.stream(VillageQuestDifficulty.contractsFor(90))
                .mapToInt(VillageQuestDifficulty.Contract::amount).max().orElse(0);
        assertTrue(advancedMaximum > entryMaximum);
        assertTrue(java.util.Arrays.stream(VillageQuestDifficulty.contractsFor(90))
                .anyMatch(contract -> contract.rewardItemId().equals("minecraft:netherite_ingot")));
    }

    @Test
    void contractSelectionWrapsSafelyForNegativeAndLargeIndexes() {
        assertEquals(VillageQuestDifficulty.contractFor(60, 0),
                VillageQuestDifficulty.contractFor(60, 10));
        assertEquals(VillageQuestDifficulty.contractFor(60, 9),
                VillageQuestDifficulty.contractFor(60, -1));
        assertNotNull(VillageQuestDifficulty.contractFor(100, 999));
    }

    @Test
    void deadlinesAndCooldownsStayManageable() {
        assertEquals(5, VillageQuestDifficulty.deadlineDays(0));
        assertEquals(4, VillageQuestDifficulty.deadlineDays(60));
        assertEquals(3, VillageQuestDifficulty.deadlineDays(90));
        assertEquals(2, VillageQuestDifficulty.cooldownDays(0));
        assertEquals(2, VillageQuestDifficulty.cooldownDays(100));
    }
}

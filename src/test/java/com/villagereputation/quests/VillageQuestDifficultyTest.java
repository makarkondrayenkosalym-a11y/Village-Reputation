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
    void everyDifficultyHasMatchingItemsAmountsAndRewards() {
        for (int reputation : new int[]{0, 30, 60, 80, 90}) {
            int size = VillageQuestDifficulty.itemsFor(reputation).length;
            assertEquals(size, VillageQuestDifficulty.amountsFor(reputation).length);
            assertEquals(size, VillageQuestDifficulty.rewardsFor(reputation).length);
            for (int amount : VillageQuestDifficulty.amountsFor(reputation)) {
                assertTrue(amount > 0);
            }
        }
    }

    @Test
    void heroContractsAreHarderAndHaveSmallerRewardsAndShorterDeadlines() {
        assertTrue(VillageQuestDifficulty.itemsFor(90).length > 0);
        assertEquals(1, VillageQuestDifficulty.deadlineDays(90));
        assertEquals(2, VillageQuestDifficulty.cooldownDays(90));
        assertTrue(java.util.Arrays.stream(VillageQuestDifficulty.rewardsFor(90)).max().orElse(0)
                < java.util.Arrays.stream(VillageQuestDifficulty.rewardsFor(60)).max().orElse(0));
        assertEquals(4, VillageQuestDifficulty.deadlineDays(0));
    }
}

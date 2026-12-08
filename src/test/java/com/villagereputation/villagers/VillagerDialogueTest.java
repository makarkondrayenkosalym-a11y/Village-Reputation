package com.villagereputation.villagers;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class VillagerDialogueTest {
    @Test
    void everyReputationBandHasMoreThanOneHundredAndFiftyLines() {
        int[] representatives = {0, 10, 30, 71, 91};
        for (int reputation : representatives) {
            assertEquals(154, VillagerDialogue.lineCountForReputation(reputation),
                    "Unexpected dialogue count for reputation " + reputation);
        }
        assertEquals(770, VillagerDialogue.totalLineCount());
    }

    @Test
    void everyBandHasTwentyTwoLinesForEachGameplayContext() {
        int[] representatives = {0, 10, 30, 71, 91};
        String[] contexts = {"greeting", "building", "gift", "trade", "theft", "assault", "help"};
        for (int reputation : representatives) {
            for (String context : contexts) {
                assertEquals(22, VillagerDialogue.lineCountForContext(reputation, context),
                        "Missing dialogue lines for " + reputation + "/" + context);
            }
        }
    }

    @Test
    void reputationBoundariesSelectTheExpectedDialogueBand() {
        assertEquals("enemy", VillagerDialogue.tierFor(0));
        assertEquals("enemy", VillagerDialogue.tierFor(9));
        assertEquals("hostile", VillagerDialogue.tierFor(10));
        assertEquals("hostile", VillagerDialogue.tierFor(29));
        assertEquals("neutral", VillagerDialogue.tierFor(30));
        assertEquals("neutral", VillagerDialogue.tierFor(70));
        assertEquals("friendly", VillagerDialogue.tierFor(71));
        assertEquals("friendly", VillagerDialogue.tierFor(90));
        assertEquals("hero", VillagerDialogue.tierFor(91));
        assertEquals("hero", VillagerDialogue.tierFor(100));
    }
}

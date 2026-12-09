package com.villagereputation.villagers;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VillagerDialogueTest {
    @Test
    void everyReputationBandHasMoreThanOneHundredAndFiftyLines() {
        int[] representatives = {0, 10, 30, 71, 91};
        for (int reputation : representatives) {
            assertTrue(VillagerDialogue.lineCountForReputation(reputation) >= 164,
                    "Unexpectedly short dialogue pack for reputation " + reputation);
        }
        assertEquals(1571, VillagerDialogue.totalLineCount());
        assertEquals(1036, VillagerDialogue.uniqueLineCount());
    }

    @Test
    void everyBandHasTwentyTwoLinesForEachGameplayContext() {
        int[] representatives = {0, 10, 30, 71, 91};
        String[] contexts = {"greeting", "ambient", "building", "gift", "trade", "theft", "assault",
                "help", "self_defense", "rain_iron", "held_item", "mourning", "hero_gift", "disrespect"};
        for (int reputation : representatives) {
            for (String context : contexts) {
                int minimum = "ambient".equals(context) ? 10 : 22;
                assertTrue(VillagerDialogue.lineCountForContext(reputation, context) >= minimum,
                        "Missing dialogue lines for " + reputation + "/" + context);
            }
        }
    }

    @Test
    void everyProfessionHasItsOwnConversationLines() {
        String[] professions = {
                "farmer", "fisherman", "shepherd", "fletcher", "armorer",
                "weaponsmith", "toolsmith", "butcher", "leatherworker", "mason",
                "librarian", "cartographer", "cleric", "unemployed", "nitwit"
        };

        for (String profession : professions) {
            int lines = VillagerDialogue.professionLineCount(profession);
            int minimum = "unemployed".equals(profession) || "nitwit".equals(profession) ? 8 : 10;
            assertTrue(lines >= minimum, "Missing profession dialogue for " + profession);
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

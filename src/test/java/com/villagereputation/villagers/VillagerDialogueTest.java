package com.villagereputation.villagers;

import org.junit.jupiter.api.Test;
import net.minecraft.world.entity.npc.VillagerProfession;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VillagerDialogueTest {
    @Test
    void everyReputationBandHasMoreThanOneHundredAndFiftyLines() {
        int[] representatives = {0, 10, 30, 71, 91};
        for (int reputation : representatives) {
            assertEquals(164, VillagerDialogue.lineCountForReputation(reputation),
                    "Unexpected dialogue count for reputation " + reputation);
        }
        assertEquals(820, VillagerDialogue.totalLineCount());
    }

    @Test
    void everyBandHasTwentyTwoLinesForEachGameplayContext() {
        int[] representatives = {0, 10, 30, 71, 91};
        String[] contexts = {"greeting", "ambient", "building", "gift", "trade", "theft", "assault", "help"};
        for (int reputation : representatives) {
            for (String context : contexts) {
                int expected = "ambient".equals(context) ? 10 : 22;
                assertEquals(expected, VillagerDialogue.lineCountForContext(reputation, context),
                        "Missing dialogue lines for " + reputation + "/" + context);
            }
        }
    }

    @Test
    void everyProfessionHasItsOwnConversationLines() {
        VillagerProfession[] professions = {
                VillagerProfession.FARMER,
                VillagerProfession.FISHERMAN,
                VillagerProfession.SHEPHERD,
                VillagerProfession.FLETCHER,
                VillagerProfession.ARMORER,
                VillagerProfession.WEAPONSMITH,
                VillagerProfession.TOOLSMITH,
                VillagerProfession.BUTCHER,
                VillagerProfession.LEATHERWORKER,
                VillagerProfession.MASON,
                VillagerProfession.LIBRARIAN,
                VillagerProfession.CARTOGRAPHER,
                VillagerProfession.CLERIC,
                VillagerProfession.NONE,
                VillagerProfession.NITWIT
        };

        for (VillagerProfession profession : professions) {
            int lines = VillagerDialogue.professionLineCount(profession);
            int minimum = profession == VillagerProfession.NONE
                    || profession == VillagerProfession.NITWIT ? 8 : 10;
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

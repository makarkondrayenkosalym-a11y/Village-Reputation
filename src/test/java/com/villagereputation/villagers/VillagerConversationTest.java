package com.villagereputation.villagers;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VillagerConversationTest {
    @Test
    void everyPlayerReplyHasAReadableLine() {
        assertEquals(13, VillagerConversation.optionCount());
        for (int choice = 0; choice < VillagerConversation.optionCount(); choice++) {
            String line = VillagerConversation.playerLine(choice);
            assertTrue(line != null && !line.isBlank(), "Missing player reply " + choice);
        }
    }

    @Test
    void invalidReplyIndexesAreRejected() {
        assertNull(VillagerConversation.playerLine(-1));
        assertNull(VillagerConversation.playerLine(13));
    }

    @Test
    void everyFollowUpChoiceWaitsThreeSeconds() {
        assertEquals(60L, VillagerConversation.promptDelayTicks());
    }

    @Test
    void conversationHasAReasonableMaximumDuration() {
        assertEquals(1800L, VillagerConversation.maxConversationTicks());
    }

    @Test
    void conversationIncludesExplicitHelpAndTradeChoices() {
        assertEquals("Нужна ли помощь?", VillagerConversation.playerLine(3));
        assertEquals("Давай поторгуем.", VillagerConversation.playerLine(4));
        assertEquals("Можно попросить немного еды?", VillagerConversation.playerLine(12));
    }
}

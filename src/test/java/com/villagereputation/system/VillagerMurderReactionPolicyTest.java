package com.villagereputation.system;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class VillagerMurderReactionPolicyTest {
    @Test
    void highReputationMakesWitnessesHopeItWasAnAccidentButDoesNotEraseFear() {
        assertTrue(VillagerMurderReactionPolicy.mayBeTreatedAsAccident(71));
        assertTrue(VillagerMurderReactionPolicy.reaction(71, 0).contains("случайность"));
        assertTrue(VillagerMurderReactionPolicy.reaction(100, 1).contains("помогал"));
    }

    @Test
    void lowerReputationProducesFearAndHostilityAtClearBoundaries() {
        assertFalse(VillagerMurderReactionPolicy.mayBeTreatedAsAccident(70));
        assertEquals(1, VillagerMurderReactionPolicy.tierFor(31));
        assertEquals(0, VillagerMurderReactionPolicy.tierFor(30));
        assertTrue(VillagerMurderReactionPolicy.reaction(30, 0).contains("Убийца"));
        assertTrue(VillagerMurderReactionPolicy.reaction(50, 0).contains("Не подходи"));
    }

    @Test
    void eachReputationBandHasDistinctPleadingForLifeLines() {
        assertTrue(VillagerMurderReactionPolicy.pleadingReaction(90, 0)
                .contains("не убивай меня"));
        assertTrue(VillagerMurderReactionPolicy.pleadingReaction(50, 0)
                .contains("оставь меня в живых"));
        assertTrue(VillagerMurderReactionPolicy.pleadingReaction(10, 0)
                .contains("Не подходи"));
        assertTrue(VillagerMurderReactionPolicy.pleadingLineCount(90) >= 4);
        assertTrue(VillagerMurderReactionPolicy.pleadingLineCount(50) >= 4);
        assertTrue(VillagerMurderReactionPolicy.pleadingLineCount(10) >= 4);
    }

    @Test
    void pleadingAndOrdinaryReactionSelectionAlwaysReturnValidLines() {
        for (int reputation = 0; reputation <= 100; reputation++) {
            for (int variant = -8; variant <= 8; variant++) {
                String reaction = VillagerMurderReactionPolicy.reaction(reputation, variant);
                String plea = VillagerMurderReactionPolicy.pleadingReaction(reputation, variant);
                assertNotNull(reaction);
                assertNotNull(plea);
                assertFalse(reaction.isBlank());
                assertFalse(plea.isBlank());
            }
        }
    }
}

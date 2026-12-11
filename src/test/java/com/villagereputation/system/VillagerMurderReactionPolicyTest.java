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
    void reactionSelectionAlwaysReturnsAValidLine() {
        for (int reputation = 0; reputation <= 100; reputation++) {
            for (int variant = -8; variant <= 8; variant++) {
                assertNotNull(VillagerMurderReactionPolicy.reaction(reputation, variant));
                assertFalse(VillagerMurderReactionPolicy.reaction(reputation, variant).isBlank());
            }
        }
    }
}

package com.villagereputation.quests;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class LostDogQuestPolicyTest {
    @Test
    void dogSpawnsOnlyInTheNearbyVillageRing() {
        assertFalse(LostDogQuestPolicy.isValidSpawnDistance(17.0D * 17.0D));
        assertTrue(LostDogQuestPolicy.isValidSpawnDistance(18.0D * 18.0D));
        assertTrue(LostDogQuestPolicy.isValidSpawnDistance(34.0D * 34.0D));
        assertFalse(LostDogQuestPolicy.isValidSpawnDistance(35.0D * 35.0D));
    }
    @Test
    void dogQuestNeedsThePlayerAndTheirDogBackAtTheOriginalGiver() {
        assertFalse(LostDogQuestPolicy.isReturned(9 * 9, 0, 0));
        assertFalse(LostDogQuestPolicy.isReturned(0, 13 * 13, 0));
        assertFalse(LostDogQuestPolicy.isReturned(0, 0, 13 * 13));
        assertTrue(LostDogQuestPolicy.isReturned(8 * 8, 12 * 12, 12 * 12));
        assertEquals(8, LostDogQuestPolicy.REPUTATION_REWARD);
    }
    @Test
    void expiryDoesNotCloseTheQuestOnItsLastValidDay() {
        assertFalse(LostDogQuestPolicy.isExpired(5, 5));
        assertTrue(LostDogQuestPolicy.isExpired(6, 5));
    }
}

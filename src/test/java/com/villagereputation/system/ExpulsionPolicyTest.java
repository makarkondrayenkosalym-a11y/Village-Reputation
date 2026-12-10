package com.villagereputation.system;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ExpulsionPolicyTest {
    @Test
    void tradeUnlocksAtTenReputation() {
        assertFalse(ExpulsionPolicy.canTrade(0));
        assertFalse(ExpulsionPolicy.canTrade(4));
        assertFalse(ExpulsionPolicy.canTrade(9));
        assertTrue(ExpulsionPolicy.canTrade(10));
        assertTrue(ExpulsionPolicy.canTrade(100));
    }

    @Test
    void expulsionAppliesOnlyToReputationOneThroughFour() {
        assertFalse(ExpulsionPolicy.shouldWarn(0));
        assertTrue(ExpulsionPolicy.shouldWarn(1));
        assertTrue(ExpulsionPolicy.shouldWarn(4));
        assertFalse(ExpulsionPolicy.shouldWarn(5));
        assertFalse(ExpulsionPolicy.shouldWarn(10));
        assertFalse(ExpulsionPolicy.shouldWarn(100));
    }

    @Test
    void guardsWaitTwentyFiveSecondsAndStopAtOneHundredBlocks() {
        assertFalse(ExpulsionPolicy.shouldAttack(4, 50.0D, ExpulsionPolicy.GRACE_TICKS - 1L));
        assertTrue(ExpulsionPolicy.shouldAttack(4, 100.0D, ExpulsionPolicy.GRACE_TICKS));
        assertFalse(ExpulsionPolicy.shouldAttack(4, 100.01D, ExpulsionPolicy.GRACE_TICKS));
        assertFalse(ExpulsionPolicy.shouldAttack(0, 50.0D, Long.MAX_VALUE));
        assertFalse(ExpulsionPolicy.shouldAttack(5, 50.0D, Long.MAX_VALUE));
    }
}

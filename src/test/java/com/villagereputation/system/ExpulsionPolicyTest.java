package com.villagereputation.system;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ExpulsionPolicyTest {
    @Test
    void warningAppliesOnlyToReputationOneThroughNineteen() {
        assertFalse(ExpulsionPolicy.shouldWarn(0));
        assertTrue(ExpulsionPolicy.shouldWarn(1));
        assertTrue(ExpulsionPolicy.shouldWarn(19));
        assertFalse(ExpulsionPolicy.shouldWarn(20));
        assertFalse(ExpulsionPolicy.shouldWarn(100));
    }

    @Test
    void guardsWaitTwentyFiveSecondsAndStopAtOneHundredBlocks() {
        assertFalse(ExpulsionPolicy.shouldAttack(19, 50.0D, ExpulsionPolicy.GRACE_TICKS - 1L));
        assertTrue(ExpulsionPolicy.shouldAttack(19, 100.0D, ExpulsionPolicy.GRACE_TICKS));
        assertFalse(ExpulsionPolicy.shouldAttack(19, 100.01D, ExpulsionPolicy.GRACE_TICKS));
        assertFalse(ExpulsionPolicy.shouldAttack(0, 50.0D, Long.MAX_VALUE));
        assertFalse(ExpulsionPolicy.shouldAttack(20, 50.0D, Long.MAX_VALUE));
    }
}

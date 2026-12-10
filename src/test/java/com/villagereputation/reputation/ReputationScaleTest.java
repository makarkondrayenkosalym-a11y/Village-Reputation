package com.villagereputation.reputation;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class ReputationScaleTest {
    @Test
    void reputationMilestonesHaveExpectedTradePrices() {
        assertEquals(3.00D, ReputationScale.priceMultiplier(0), 0.00001D);
        assertEquals(2.50D, ReputationScale.priceMultiplier(10), 0.00001D);
        assertEquals(2.00D, ReputationScale.priceMultiplier(20), 0.00001D);
        assertEquals(1.50D, ReputationScale.priceMultiplier(30), 0.00001D);
        assertEquals(1.20D, ReputationScale.priceMultiplier(40), 0.00001D);
        assertEquals(1.00D, ReputationScale.priceMultiplier(50), 0.00001D);
        assertEquals(0.95D, ReputationScale.priceMultiplier(60), 0.00001D);
        assertEquals(0.85D, ReputationScale.priceMultiplier(70), 0.00001D);
        assertEquals(0.70D, ReputationScale.priceMultiplier(80), 0.00001D);
        assertEquals(0.55D, ReputationScale.priceMultiplier(90), 0.00001D);
        assertEquals(0.25D, ReputationScale.priceMultiplier(100), 0.00001D);
    }

    @Test
    void signedReputationChangesClampSafelyWithoutIntegerOverflow() {
        assertEquals(100, ReputationScale.applyChange(50, Integer.MAX_VALUE));
        assertEquals(0, ReputationScale.applyChange(50, Integer.MIN_VALUE));
        assertEquals(5, ReputationScale.applyChange(-20, 5));
        assertEquals(95, ReputationScale.applyChange(105, -5));
        assertEquals(50, ReputationScale.applyChange(50, 0));
    }

    @Test
    void neutralStartingReputationKeepsNormalPrices() {
        assertEquals(1.00D, ReputationScale.priceMultiplier(50), 0.00001D);
    }

    @Test
    void valuesOutsideRangeAreClamped() {
        assertEquals(3.00D, ReputationScale.priceMultiplier(-100), 0.00001D);
        assertEquals(0.25D, ReputationScale.priceMultiplier(500), 0.00001D);
    }

    @Test
    void positiveGainsSlowDownNearHeroStatus() {
        assertEquals(6, ReputationScale.applyPositiveGain(79, 6));
        assertEquals(3, ReputationScale.applyPositiveGain(80, 6));
        assertEquals(1, ReputationScale.applyPositiveGain(90, 4));
        assertEquals(1, ReputationScale.applyPositiveGain(99, 1));
        assertEquals(-5, ReputationScale.applyPositiveGain(95, -5));
    }

    @Test
    void interpolationIsMonotonic() {
        double previous = ReputationScale.priceMultiplier(0);
        for (int score = 1; score <= 100; score++) {
            double current = ReputationScale.priceMultiplier(score);
            org.junit.jupiter.api.Assertions.assertTrue(current <= previous,
                    "Price factor increased at reputation " + score);
            previous = current;
        }
    }
}

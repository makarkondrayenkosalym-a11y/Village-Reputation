package com.villagereputation.reputation;

/**
 * Centralized reputation pricing curve.
 * A neutral reputation of 50 keeps the vanilla trade price unchanged.
 * Poor reputation raises prices; trusted residents offer gradual discounts.
 */
public final class ReputationScale {
    private static final int[] REPUTATION_POINTS = {0, 10, 25, 49, 50, 74, 89, 99, 100};
    private static final double[] PRICE_FACTORS = {
            2.50D, 2.50D, 2.00D, 1.05D, 1.00D, 1.00D, 0.80D, 0.60D, 0.10D
    };

    public static double priceMultiplier(int reputation) {
        int score = Math.max(0, Math.min(100, reputation));
        for (int i = 0; i < REPUTATION_POINTS.length - 1; i++) {
            int left = REPUTATION_POINTS[i];
            int right = REPUTATION_POINTS[i + 1];
            if (score <= right) {
                double progress = (score - left) / (double) (right - left);
                return PRICE_FACTORS[i] + (PRICE_FACTORS[i + 1] - PRICE_FACTORS[i]) * progress;
            }
        }
        return PRICE_FACTORS[PRICE_FACTORS.length - 1];
    }

    /**
     * Positive reputation gains slow down near the top of the scale.
     * This keeps 90+ as a long-term achievement without making early progress grindy.
     */
    public static int applyPositiveGain(int reputation, int requestedChange) {
        if (requestedChange <= 0) return requestedChange;
        int score = Math.max(0, Math.min(100, reputation));
        double factor = score >= 90 ? 0.25D : score >= 80 ? 0.50D : 1.0D;
        return Math.max(1, (int) Math.ceil(requestedChange * factor));
    }

    private ReputationScale() {}
}

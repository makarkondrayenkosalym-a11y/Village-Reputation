package com.villagereputation.reputation;

/**
 * Centralized reputation pricing curve.
 * Reputation 50 keeps vanilla prices; each trust milestone makes trade more rewarding.
 */
public final class ReputationScale {
    private static final int[] REPUTATION_POINTS = {0, 10, 20, 30, 40, 50, 60, 70, 80, 90, 100};
    private static final double[] PRICE_FACTORS = {
            3.00D, 2.50D, 2.00D, 1.50D, 1.20D, 1.00D, 0.95D, 0.85D, 0.70D, 0.55D, 0.25D
    };

    /** Applies a signed change without allowing integer overflow before clamping. */
    public static int applyChange(int reputation, int requestedChange) {
        long current = Math.max(0L, Math.min(100L, reputation));
        long result = current + (long) requestedChange;
        return (int) Math.max(0L, Math.min(100L, result));
    }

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

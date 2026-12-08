package com.villagereputation.system;

/**
 * Rules for village expulsion. Reputation zero remains a separate, full enemy state.
 */
public final class ExpulsionPolicy {
    public static final int WARNING_REPUTATION_THRESHOLD = 20;
    public static final int GRACE_TICKS = 20 * 25;
    public static final double EXIT_RADIUS = 100.0D;

    public static boolean shouldWarn(int reputation) {
        return reputation > 0 && reputation < WARNING_REPUTATION_THRESHOLD;
    }

    public static boolean shouldAttack(int reputation, double distanceFromCenter, long elapsedTicks) {
        return shouldWarn(reputation)
                && distanceFromCenter <= EXIT_RADIUS
                && elapsedTicks >= GRACE_TICKS;
    }

    private ExpulsionPolicy() {}
}

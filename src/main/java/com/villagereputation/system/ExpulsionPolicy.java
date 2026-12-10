package com.villagereputation.system;

/**
 * Reputation gates for village trade and expulsion.
 * Players below five reputation are escorted out; trade is unavailable below ten.
 */
public final class ExpulsionPolicy {
    public static final int TRADE_REPUTATION_THRESHOLD = 10;
    public static final int EXPULSION_REPUTATION_THRESHOLD = 5;
    public static final int WARNING_REPUTATION_THRESHOLD = EXPULSION_REPUTATION_THRESHOLD;
    public static final int GRACE_TICKS = 20 * 25;
    public static final double EXIT_RADIUS = 100.0D;

    public static boolean canTrade(int reputation) {
        return reputation >= TRADE_REPUTATION_THRESHOLD;
    }

    public static boolean shouldWarn(int reputation) {
        return reputation > 0 && reputation < EXPULSION_REPUTATION_THRESHOLD;
    }

    public static boolean shouldAttack(int reputation, double distanceFromCenter, long elapsedTicks) {
        return shouldWarn(reputation)
                && distanceFromCenter <= EXIT_RADIUS
                && elapsedTicks >= GRACE_TICKS;
    }

    private ExpulsionPolicy() {}
}

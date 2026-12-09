package com.villagereputation.data;

/**
 * Relationship values are signed: positive values mean friendship,
 * negative values mean dislike or hostility.
 */
public final class RelationshipPolicy {
    public static final int MINIMUM = -100;
    public static final int MAXIMUM = 100;
    public static final int AVOID_THRESHOLD = -35;
    public static final int FRIEND_THRESHOLD = 35;

    public static int clamp(int value) {
        return Math.max(MINIMUM, Math.min(MAXIMUM, value));
    }

    public static boolean shouldAvoid(int value) {
        return value <= AVOID_THRESHOLD;
    }

    public static boolean shouldApproach(int value) {
        return value >= FRIEND_THRESHOLD;
    }

    private RelationshipPolicy() {}
}

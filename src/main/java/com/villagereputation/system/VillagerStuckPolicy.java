package com.villagereputation.system;

/** Conservative rules for detecting genuinely stalled villager navigation. */
public final class VillagerStuckPolicy {
    public static final long SAMPLE_INTERVAL_TICKS = 20L;
    public static final long STUCK_TIMEOUT_TICKS = 2_400L;
    public static final long TELEPORT_COOLDOWN_TICKS = 6_000L;
    public static final double MIN_MOVEMENT_SQUARED = 0.25D;

    public static boolean shouldTrack(boolean activePath, boolean talking, boolean sleeping,
                                      boolean panicking, boolean recentlyHurt,
                                      boolean riding, boolean interacting, boolean inWater) {
        return activePath && !talking && !sleeping && !panicking && !recentlyHurt
                && !riding && !interacting && !inWater;
    }

    public static boolean shouldTeleport(long now, long stalledSince, long cooldownUntil,
                                         boolean noProgress) {
        return noProgress && now >= cooldownUntil
                && now >= stalledSince
                && now - stalledSince >= STUCK_TIMEOUT_TICKS;
    }

    public static boolean hasMoved(double previousX, double previousY, double previousZ,
                                    double x, double y, double z) {
        double dx = x - previousX;
        double dy = y - previousY;
        double dz = z - previousZ;
        return dx * dx + dy * dy + dz * dz >= MIN_MOVEMENT_SQUARED;
    }

    private VillagerStuckPolicy() {}
}

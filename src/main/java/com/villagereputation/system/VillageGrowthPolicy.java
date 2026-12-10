package com.villagereputation.system;

/**
 * Small, pure policy helpers for village population and guard balancing.
 * Kept independent of Minecraft registries so the rules are easy to test.
 */
public final class VillageGrowthPolicy {
    public static final long RESIDENT_CHECK_INTERVAL_TICKS = 6_000L;
    public static final int MAX_RESIDENTS_PER_CHECK = 3;
    public static final int STANDARD_POPULATION_TARGET = 24;
    public static final int LARGE_POPULATION_TARGET = 30;
    public static final int MAX_GUARDS = 8;

    public static int targetPopulation(boolean largeVillage) {
        return largeVillage ? LARGE_POPULATION_TARGET : STANDARD_POPULATION_TARGET;
    }

    /**
     * Round up so every group of up to four residents is covered by a guard.
     * The result is capped to avoid runaway entity counts in very large towns.
     */
    public static int desiredGuards(int population) {
        return desiredGuards(population, MAX_GUARDS);
    }

    /** Uses the configured cap while retaining the default cap for old callers. */
    public static int desiredGuards(int population, int configuredLimit) {
        if (population <= 0 || configuredLimit <= 0) return 0;
        int required = (int) Math.min(Integer.MAX_VALUE, ((long) population + 3L) / 4L);
        return Math.min(required, configuredLimit);
    }

    private VillageGrowthPolicy() {}
}

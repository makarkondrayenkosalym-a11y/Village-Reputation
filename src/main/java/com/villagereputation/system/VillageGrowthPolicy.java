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
        if (population <= 0) return 0;
        return Math.min(MAX_GUARDS, (population + 3) / 4);
    }

    private VillageGrowthPolicy() {}
}

package com.villagereputation.system;

/**
 * Pure rules for village food production and stock limits.
 * One food unit represents a shared ration for approximately four residents.
 */
public final class VillageEconomyPolicy {
    public static final int MAX_STOCK_PER_ITEM = 4096;

    public static int dailyFoodRequired(int population) {
        if (population <= 0) return 0;
        return Math.max(1, (population + 3) / 4);
    }

    /**
     * Farmers produce two units each; highly diligent farms produce one extra.
     * Fishermen and butchers each contribute one additional food unit.
     * Production is capped to avoid runaway stock growth in tiny settlements.
     */
    public static int dailyFoodProduction(int population, int farmers,
                                          int otherFoodWorkers, int averageDiligence) {
        if (population <= 0) return 0;
        int safeFarmers = Math.max(0, farmers);
        int safeOtherWorkers = Math.max(0, otherFoodWorkers);
        int diligenceBonus = Math.max(0, Math.min(100, averageDiligence)) >= 75 ? safeFarmers : 0;
        int produced = safeFarmers * 2 + diligenceBonus + safeOtherWorkers;
        return Math.min(population * 2, produced);
    }

    private VillageEconomyPolicy() {}
}

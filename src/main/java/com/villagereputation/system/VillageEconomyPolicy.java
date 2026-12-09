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

    /** Converts complete groups of three wheat into one loaf. */
    public static int breadFromWheat(int wheat) {
        return Math.max(0, wheat) / 3;
    }

    public static int addToStock(int current, int amount) {
        if (amount <= 0) return Math.max(0, current);
        return Math.min(MAX_STOCK_PER_ITEM, Math.max(0, current) + amount);
    }

    /**
     * Scarce goods become more expensive; abundant stored goods become cheaper.
     * The adjustment is additive to the existing reputation and settlement modifiers.
     */
    public static double stockPriceAdjustment(int stock) {
        if (stock <= 2) return 0.12D;
        if (stock >= 24) return -Math.min(0.20D, (stock - 16) * 0.005D);
        return 0.0D;
    }

    private VillageEconomyPolicy() {}
}

package com.villagereputation.system;

import java.util.Map;

/**
 * Pure rules for village food production and stock limits.
 * One food unit represents a shared ration for approximately four residents.
 */
public final class VillageEconomyPolicy {
    public static final int MAX_STOCK_PER_ITEM = 4096;
    public static final int HOUSE_WOOD_COST = 20;
    public static final int HOUSE_STONE_COST = 20;

    /** Exact shared-stock materials consumed by one newly built house. */
    public record HouseMaterialCost(String woodItemId, int stoneAmount, int cobblestoneAmount) {}

    /**
     * A house needs twenty items of one available plank type OR one log type, plus
     * twenty combined stone/cobblestone. The caller passes only tag-validated wood.
     */
    public static HouseMaterialCost houseMaterialCost(Map<String, Integer> plankStocks,
                                                       Map<String, Integer> logStocks,
                                                       int stone, int cobblestone) {
        int safeStone = Math.max(0, stone);
        int safeCobblestone = Math.max(0, cobblestone);
        if ((long) safeStone + safeCobblestone < HOUSE_STONE_COST) return null;
        String woodItem = firstAffordableWood(plankStocks);
        if (woodItem == null) woodItem = firstAffordableWood(logStocks);
        if (woodItem == null) return null;
        int cobblestoneUsed = Math.min(HOUSE_STONE_COST, safeCobblestone);
        return new HouseMaterialCost(woodItem, HOUSE_STONE_COST - cobblestoneUsed,
                cobblestoneUsed);
    }

    private static String firstAffordableWood(Map<String, Integer> stocks) {
        if (stocks == null) return null;
        return stocks.entrySet().stream()
                .filter(entry -> entry.getKey() != null && !entry.getKey().isBlank()
                        && entry.getValue() != null && entry.getValue() >= HOUSE_WOOD_COST)
                .sorted(Map.Entry.comparingByKey())
                .map(Map.Entry::getKey)
                .findFirst().orElse(null);
    }

    public static int dailyFoodRequired(int population) {
        if (population <= 0) return 0;
        return Math.max(1, population / 4 + (population % 4 == 0 ? 0 : 1));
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
        long produced = (long) safeFarmers * 2L + diligenceBonus + safeOtherWorkers;
        long populationCap = (long) population * 2L;
        return (int) Math.min(Integer.MAX_VALUE, Math.min(populationCap, produced));
    }

    /** Converts complete groups of three wheat into one loaf. */
    public static int breadFromWheat(int wheat) {
        return Math.max(0, wheat) / 3;
    }

    public record FoodOutcome(int foodDelta, int wealthDelta, int wellbeingDelta) {}

    /**
     * Stockpiles can feed a village for a while, but they do not make a day with
     * insufficient production economically healthy forever.
     */
    public static FoodOutcome dailyFoodOutcome(int production, int required, int consumed) {
        int safeProduction = Math.max(0, production);
        int safeRequired = Math.max(0, required);
        int safeConsumed = Math.max(0, consumed);
        if (safeConsumed < safeRequired) {
            long shortage = (long) safeRequired - safeConsumed;
            return new FoodOutcome(-(int) Math.min(18L, shortage * 6L),
                    -(int) Math.min(3L, shortage), -(int) Math.min(15L, shortage * 5L));
        }
        int balance = safeProduction - safeRequired;
        if (balance >= 2) return new FoodOutcome(4, 0, 2);
        if (balance >= 0) return new FoodOutcome(2, 0, 1);
        return new FoodOutcome(-2, 0, -1);
    }

    /** Converts three paper and one leather into one book. */
    public static int booksFromMaterials(int paper, int leather) {
        return Math.min(Math.max(0, paper) / 3, Math.max(0, leather));
    }

    public static int addToStock(int current, int amount) {
        if (amount <= 0) return Math.min(MAX_STOCK_PER_ITEM, Math.max(0, current));
        long total = (long) Math.max(0, current) + amount;
        return (int) Math.min(MAX_STOCK_PER_ITEM, total);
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

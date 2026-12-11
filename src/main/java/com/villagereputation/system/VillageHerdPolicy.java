package com.villagereputation.system;

/** Vanilla animal limits for the village shepherd. */
public final class VillageHerdPolicy {
    public static final int STARTER_SHEEP = 2;
    public static final int MAX_SHEEP = 8;
    public static final int MAX_COWS = 4;
    public static final int BREED_WHEAT_COST = 2;
    public static final long BREED_INTERVAL_TICKS = 12_000L;
    public static final int PEN_SEARCH_ATTEMPTS = 160;
    public static final long PEN_SEARCH_INTERVAL_TICKS = 200L;

    public static boolean shouldSpawnStarterSheep(int currentSheep, boolean alreadySeeded) {
        return !alreadySeeded && currentSheep == 0;
    }

    public static boolean canBreed(int currentAnimals, int maximumAnimals, int wheatStock) {
        return currentAnimals >= 2 && currentAnimals < maximumAnimals
                && wheatStock >= BREED_WHEAT_COST;
    }

    public static int acceptedResourceAmount(int currentStock, int requested) {
        return Math.max(0, Math.min(Math.max(0, requested),
                VillageEconomyPolicy.MAX_STOCK_PER_ITEM - Math.max(0, currentStock)));
    }

    private VillageHerdPolicy() {}
}

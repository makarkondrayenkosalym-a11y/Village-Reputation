package com.villagereputation.quests;

/**
 * Reputation-scaled village supply contracts.
 * Higher standing means residents trust the player with rarer and larger requests,
 * while the reward becomes deliberately smaller in the hero tier.
 */
public final class VillageQuestDifficulty {
    private static final String[][] ITEMS = {
            {"minecraft:bread", "minecraft:oak_planks", "minecraft:carrot", "minecraft:torch",
                    "minecraft:wheat", "minecraft:potato", "minecraft:cobblestone"},
            {"minecraft:bread", "minecraft:oak_planks", "minecraft:iron_ingot", "minecraft:carrot",
                    "minecraft:torch", "minecraft:coal", "minecraft:wheat"},
            {"minecraft:iron_ingot", "minecraft:gold_ingot", "minecraft:cooked_beef", "minecraft:arrow",
                    "minecraft:glass", "minecraft:lantern", "minecraft:bookshelf"},
            {"minecraft:gold_ingot", "minecraft:diamond", "minecraft:emerald", "minecraft:obsidian",
                    "minecraft:ender_pearl", "minecraft:iron_block", "minecraft:golden_carrot"},
            {"minecraft:diamond", "minecraft:emerald", "minecraft:obsidian", "minecraft:ender_pearl",
                    "minecraft:golden_apple", "minecraft:enchanted_book", "minecraft:netherite_ingot"}
    };

    private static final int[][] AMOUNTS = {
            {4, 8, 8, 8, 12, 8, 12},
            {8, 16, 4, 16, 16, 8, 24},
            {8, 4, 8, 16, 16, 8, 4},
            {8, 2, 8, 8, 8, 2, 4},
            {6, 24, 32, 24, 8, 4, 1}
    };

    private static final int[][] REWARDS = {
            {5, 5, 4, 4, 4, 4, 4},
            {5, 4, 7, 4, 4, 5, 4},
            {6, 6, 5, 5, 5, 6, 6},
            {5, 6, 5, 6, 5, 6, 5},
            {2, 2, 3, 2, 3, 3, 4}
    };

    public static int tierFor(int reputation) {
        int score = Math.max(0, Math.min(100, reputation));
        if (score < 30) return 0;
        if (score < 60) return 1;
        if (score < 80) return 2;
        if (score < 90) return 3;
        return 4;
    }

    public static String[] itemsFor(int reputation) {
        return ITEMS[tierFor(reputation)].clone();
    }

    public static int[] amountsFor(int reputation) {
        return AMOUNTS[tierFor(reputation)].clone();
    }

    public static int[] rewardsFor(int reputation) {
        return REWARDS[tierFor(reputation)].clone();
    }

    public static int deadlineDays(int reputation) {
        return switch (tierFor(reputation)) {
            case 0 -> 4;
            case 1, 2 -> 3;
            case 3 -> 2;
            default -> 1;
        };
    }

    public static int cooldownDays(int reputation) {
        return tierFor(reputation) == 4 ? 2 : 3;
    }

    public static String tierName(int reputation) {
        return tierNameForTier(tierFor(reputation));
    }

    public static String tierNameForTier(int tier) {
        return switch (Math.max(0, Math.min(4, tier))) {
            case 0 -> "Простое";
            case 1 -> "Обычное";
            case 2 -> "Сложное";
            case 3 -> "Экспертное";
            default -> "Легендарное";
        };
    }

    private VillageQuestDifficulty() {}
}

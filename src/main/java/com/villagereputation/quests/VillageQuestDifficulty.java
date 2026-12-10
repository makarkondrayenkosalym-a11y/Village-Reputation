package com.villagereputation.quests;

/**
 * Reputation-scaled village contracts.
 *
 * The player gets a mix of food, building, guard-supply and valuable-material
 * requests. Better standing unlocks larger contracts and more valuable rewards.
 */
public final class VillageQuestDifficulty {
    public record Contract(String category, String itemId, int amount,
                           String rewardItemId, int rewardAmount, int reputationReward) {
        public Contract {
            if (category == null || category.isBlank()
                    || itemId == null || itemId.isBlank()
                    || rewardItemId == null || rewardItemId.isBlank()
                    || amount < 1 || rewardAmount < 1 || reputationReward < 1) {
                throw new IllegalArgumentException("Invalid village contract");
            }
        }

        public String key() {
            return itemId + "|" + amount + "|" + rewardItemId + "|" + rewardAmount;
        }
    }

    private static final Contract[][] CONTRACTS = {
            {
                    c("Продовольственная поставка", "minecraft:wheat", 16, "minecraft:bread", 6, 3),
                    c("Овощи для жителей", "minecraft:carrot", 16, "minecraft:baked_potato", 6, 3),
                    c("Запас картофеля", "minecraft:potato", 20, "minecraft:iron_nugget", 12, 3),
                    c("Материалы для домов", "minecraft:oak_planks", 24, "minecraft:torch", 16, 3),
                    c("Камень для ремонта", "minecraft:cobblestone", 32, "minecraft:iron_nugget", 16, 3),
                    c("Топливо для кузницы", "minecraft:coal", 16, "minecraft:iron_ingot", 2, 4),
                    c("Мясо к общему столу", "minecraft:cooked_chicken", 12, "minecraft:bread", 8, 4),
                    c("Шерсть для одежды", "minecraft:white_wool", 12, "minecraft:iron_ingot", 2, 4),
                    c("Кожа для ремесленника", "minecraft:leather", 8, "minecraft:bread", 10, 4),
                    c("Снабжение фонарями", "minecraft:torch", 24, "minecraft:iron_ingot", 2, 4)
            },
            {
                    c("Большая поставка хлеба", "minecraft:bread", 32, "minecraft:iron_ingot", 5, 5),
                    c("Мясо для поселения", "minecraft:cooked_porkchop", 24, "minecraft:emerald", 3, 5),
                    c("Мясо для каравана", "minecraft:cooked_beef", 24, "minecraft:emerald", 3, 5),
                    c("Овощи на зиму", "minecraft:carrot", 40, "minecraft:gold_ingot", 4, 5),
                    c("Доски для новых домов", "minecraft:oak_planks", 48, "minecraft:iron_ingot", 8, 5),
                    c("Железо для мастерских", "minecraft:iron_ingot", 16, "minecraft:gold_ingot", 5, 6),
                    c("Кожа для торговли", "minecraft:leather", 20, "minecraft:emerald", 4, 6),
                    c("Шерсть для поселения", "minecraft:white_wool", 24, "minecraft:emerald", 4, 6),
                    c("Стекло для окон", "minecraft:glass", 32, "minecraft:gold_ingot", 4, 5),
                    c("Уголь для кузниц", "minecraft:coal", 40, "minecraft:iron_ingot", 10, 5)
            },
            {
                    c("Мясной запас для деревни", "minecraft:cooked_porkchop", 30, "minecraft:diamond", 2, 7),
                    c("Поставка жареной говядины", "minecraft:cooked_beef", 30, "minecraft:diamond", 2, 7),
                    c("Хлеб для большого праздника", "minecraft:bread", 48, "minecraft:diamond", 2, 7),
                    c("Железо для новой стражи", "minecraft:iron_ingot", 32, "minecraft:diamond", 2, 8),
                    c("Золото для караванной сделки", "minecraft:gold_ingot", 24, "minecraft:diamond", 2, 8),
                    c("Обсидиан для укреплений", "minecraft:obsidian", 24, "minecraft:diamond", 2, 8),
                    c("Жемчуг для экспедиции", "minecraft:ender_pearl", 16, "minecraft:diamond", 3, 8),
                    c("Стрелы для охраны", "minecraft:arrow", 64, "minecraft:emerald", 12, 7),
                    c("Редкие книги для библиотеки", "minecraft:book", 24, "minecraft:diamond", 2, 8),
                    c("Золотая морковь для запасов", "minecraft:golden_carrot", 24, "minecraft:diamond", 2, 8)
            },
            {
                    c("Караванный мясной заказ", "minecraft:cooked_porkchop", 48, "minecraft:diamond", 4, 8),
                    c("Большая поставка говядины", "minecraft:cooked_beef", 48, "minecraft:diamond", 4, 8),
                    c("Обсидиан для защитных ворот", "minecraft:obsidian", 48, "minecraft:diamond", 4, 9),
                    c("Жемчуг для дальней экспедиции", "minecraft:ender_pearl", 24, "minecraft:diamond", 5, 9),
                    c("Алмазы для кузнечного заказа", "minecraft:diamond", 12, "minecraft:netherite_scrap", 3, 9),
                    c("Золотые блоки для резерва", "minecraft:gold_block", 12, "minecraft:diamond", 5, 9),
                    c("Зельеваренные припасы", "minecraft:blaze_rod", 16, "minecraft:diamond", 4, 9),
                    c("Книги для королевской библиотеки", "minecraft:book", 48, "minecraft:diamond", 4, 8),
                    c("Редкий строительный груз", "minecraft:crying_obsidian", 24, "minecraft:diamond", 5, 9),
                    c("Снабжение арбалетчиков", "minecraft:crossbow", 8, "minecraft:diamond", 4, 9)
            },
            {
                    c("Легендарный мясной контракт", "minecraft:cooked_porkchop", 64, "minecraft:diamond", 5, 10),
                    c("Пир для всего поселения", "minecraft:cooked_beef", 64, "minecraft:diamond", 5, 10),
                    c("Алмазный резерв деревни", "minecraft:diamond", 24, "minecraft:netherite_ingot", 1, 10),
                    c("Незерит для кузнеца", "minecraft:netherite_scrap", 12, "minecraft:netherite_ingot", 1, 10),
                    c("Портальные материалы", "minecraft:obsidian", 64, "minecraft:netherite_scrap", 6, 10),
                    c("Груз для экспедиции в Край", "minecraft:ender_pearl", 48, "minecraft:diamond", 8, 10),
                    c("Золото для великого каравана", "minecraft:gold_ingot", 64, "minecraft:diamond", 8, 10),
                    c("Редчайшие зачарованные книги", "minecraft:enchanted_book", 8, "minecraft:netherite_scrap", 4, 10),
                    c("Золотые яблоки для госпиталя", "minecraft:golden_apple", 16, "minecraft:diamond", 8, 10),
                    c("Незеритовый заказ стражи", "minecraft:netherite_ingot", 2, "minecraft:diamond", 12, 10)
            }
    };

    private static Contract c(String category, String item, int amount,
                              String reward, int rewardAmount, int reputation) {
        return new Contract(category, item, amount, reward, rewardAmount, reputation);
    }

    public static int tierFor(int reputation) {
        int score = Math.max(0, Math.min(100, reputation));
        if (score < 30) return 0;
        if (score < 60) return 1;
        if (score < 80) return 2;
        if (score < 90) return 3;
        return 4;
    }

    public static Contract[] contractsFor(int reputation) {
        return CONTRACTS[tierFor(reputation)].clone();
    }

    public static Contract contractFor(int reputation, int index) {
        Contract[] contracts = CONTRACTS[tierFor(reputation)];
        return contracts[Math.floorMod(index, contracts.length)];
    }

    public static int contractCount(int reputation) {
        return CONTRACTS[tierFor(reputation)].length;
    }

    public static int deadlineDays(int reputation) {
        return switch (tierFor(reputation)) {
            case 0 -> 5;
            case 1 -> 4;
            case 2 -> 4;
            case 3 -> 3;
            default -> 3;
        };
    }

    public static int cooldownDays(int reputation) {
        return switch (tierFor(reputation)) {
            case 0 -> 2;
            case 1, 2 -> 2;
            default -> 2;
        };
    }

    public static String tierName(int reputation) {
        return tierNameForTier(tierFor(reputation));
    }

    public static String tierNameForTier(int tier) {
        return switch (Math.max(0, Math.min(4, tier))) {
            case 0 -> "Начальное";
            case 1 -> "Обычное";
            case 2 -> "Сложное";
            case 3 -> "Экспертное";
            default -> "Легендарное";
        };
    }

    private VillageQuestDifficulty() {}
}

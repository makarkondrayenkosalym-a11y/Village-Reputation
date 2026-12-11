package com.villagereputation.achievements;

import java.util.ArrayList;
import java.util.List;

/** Pure milestone rules for the mod's vanilla advancement tree. */
public final class VillageAchievementPolicy {
    public static List<String> reputationMilestones(int reputation) {
        int score = Math.max(0, Math.min(100, reputation));
        List<String> result = new ArrayList<>();
        if (score <= 0) {
            result.add("outcast");
            return List.copyOf(result);
        }
        if (score >= 60) result.add("first_friend");
        if (score >= 80) result.add("trusted_resident");
        if (score >= 100) result.add("village_hero");
        return List.copyOf(result);
    }

    public static List<String> questMilestones(int completedQuests) {
        int count = Math.max(0, completedQuests);
        List<String> result = new ArrayList<>();
        if (count >= 1) result.add("first_order");
        if (count >= 3) result.add("three_orders");
        if (count >= 10) result.add("ten_orders");
        if (count >= 50) result.add("fifty_orders");
        return List.copyOf(result);
    }

    public static List<String> murderMilestones(int murderedResidents) {
        int count = Math.max(0, murderedResidents);
        List<String> result = new ArrayList<>();
        if (count >= 1) result.add("murderer_hidden");
        if (count >= 5) result.add("serial_killer_hidden");
        return List.copyOf(result);
    }

    public static List<String> heroVillageMilestones(int heroVillages) {
        int count = Math.max(0, heroVillages);
        List<String> result = new ArrayList<>();
        if (count >= 3) result.add("hero_of_three_villages");
        if (count >= 5) result.add("legend_of_five_villages");
        return List.copyOf(result);
    }

    private VillageAchievementPolicy() {}
}

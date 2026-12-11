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
        if (count >= 5) result.add("five_orders");
        if (count >= 10) result.add("ten_orders");
        if (count >= 25) result.add("twenty_five_orders");
        if (count >= 50) result.add("fifty_orders");
        return List.copyOf(result);
    }

    public static List<String> eventMilestones(String eventType, int completedEvents) {
        int count = Math.max(0, completedEvents);
        List<String> result = new ArrayList<>();
        switch (eventType == null ? "" : eventType) {
            case "cat" -> {
                if (count >= 1) result.add("cat_rescuer");
                if (count >= 5) result.add("cat_collector");
            }
            case "dog" -> {
                if (count >= 1) result.add("dog_friend");
            }
            case "lost_villager" -> {
                if (count >= 1) result.add("missing_neighbor");
            }
            case "fire" -> {
                if (count >= 1) result.add("firefighter");
                if (count >= 3) result.add("firefighter_veteran");
            }
            case "golem" -> {
                if (count >= 1) result.add("golem_doctor");
            }
            case "farm" -> {
                if (count >= 1) result.add("green_thumb");
            }
            case "food" -> {
                if (count >= 1) result.add("bread_basket");
            }
            case "caravan" -> {
                if (count >= 1) result.add("caravan_friend");
            }
            case "missing_trader" -> {
                if (count >= 1) result.add("trader_returned");
            }
            case "traveler" -> {
                if (count >= 1) result.add("traveler_guide");
            }
            case "raid" -> {
                if (count >= 1) result.add("village_defender");
                if (count >= 3) result.add("village_defender_veteran");
            }
            default -> { }
        }
        return List.copyOf(result);
    }

    public static List<String> helperVillageMilestones(int helpedVillages) {
        int count = Math.max(0, helpedVillages);
        List<String> result = new ArrayList<>();
        if (count >= 3) result.add("helper_three_villages");
        if (count >= 10) result.add("helper_ten_villages");
        return List.copyOf(result);
    }

    public static List<String> eventVarietyMilestones(int distinctEventTypes) {
        int count = Math.max(0, distinctEventTypes);
        List<String> result = new ArrayList<>();
        if (count >= 5) result.add("event_variety_five");
        if (count >= 10) result.add("event_variety_all");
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

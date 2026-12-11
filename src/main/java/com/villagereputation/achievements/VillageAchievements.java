package com.villagereputation.achievements;

import com.villagereputation.VillageReputation;
import com.villagereputation.data.VillageSavedData;
import net.minecraft.advancements.Advancement;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** Awards server-side vanilla advancements and persists mod-specific counters in player data. */
public final class VillageAchievements {
    private static final String QUEST_COUNT = "vr_achievement_quest_count";
    private static final String MURDER_COUNT = "vr_achievement_murder_count";
    private static final String HERO_VILLAGES = "vr_achievement_hero_villages";
    private static final String ZERO_VILLAGES = "vr_achievement_zero_villages";
    private static final String HELPED_VILLAGES = "vr_achievement_helped_villages";
    private static final String EVENT_COUNTS = "vr_achievement_event_counts";
    private static final String EVENT_TYPES = "vr_achievement_event_types";
    private static final String CRITERION = "unlock";
    private static final String[] CATEGORIES = {"reputation", "orders", "care", "events", "secrets"};

    /** Always reveal the mod's advancement tab and its five sections when the player joins a world. */
    public static void ensureRoot(ServerPlayer player) {
        if (player == null || player.getServer() == null) return;
        MinecraftServer server = player.getServer();
        awardOne(server, player, "root");
        for (String category : CATEGORIES) awardOne(server, player, category);
    }

    public static void onReputationChanged(ServerPlayer player, VillageSavedData.Village village,
                                           int before, int after) {
        if (player == null || village == null) return;
        CompoundTag tag = player.getPersistentData();
        for (String id : VillageAchievementPolicy.reputationMilestones(after)) award(player, id);
        if (after <= 0) {
            rememberVillage(tag, ZERO_VILLAGES, village.id(), 64);
            if (tag.getInt(MURDER_COUNT) > 0) award(player, "black_mark");
        }
        if (after >= 100) {
            int heroCount = rememberVillage(tag, HERO_VILLAGES, village.id(), 5);
            for (String id : VillageAchievementPolicy.heroVillageMilestones(heroCount)) award(player, id);
            if (containsVillage(tag, ZERO_VILLAGES, village.id())) award(player, "redemption_legendary");
        }
    }

    public static void recordQuestCompletion(ServerPlayer player) {
        if (player == null) return;
        CompoundTag tag = player.getPersistentData();
        int count = Math.min(1_000_000, Math.max(0, tag.getInt(QUEST_COUNT)) + 1);
        tag.putInt(QUEST_COUNT, count);
        for (String id : VillageAchievementPolicy.questMilestones(count)) award(player, id);
    }

    /** Successful resident orders also count distinct villages and kinds of help. */
    public static void recordVillageQuestCompletion(ServerPlayer player, String villageId, String taskType) {
        if (player == null) return;
        recordQuestCompletion(player);
        CompoundTag tag = player.getPersistentData();
        int villages = rememberVillage(tag, HELPED_VILLAGES, villageId, 10);
        for (String id : VillageAchievementPolicy.helperVillageMilestones(villages)) award(player, id);
        rememberEventType(player, tag, taskType);
    }

    public static void recordLostDogCompletion(ServerPlayer player, String villageId) {
        if (player == null) return;
        recordVillageQuestCompletion(player, villageId, "dog");
        int count = incrementEventCount(player, "dog");
        for (String id : VillageAchievementPolicy.eventMilestones("dog", count)) award(player, id);
    }

    public static void recordEventCompletion(ServerPlayer player, String eventType, String villageId) {
        if (player == null) return;
        recordVillageQuestCompletion(player, villageId, eventType);
        int count = incrementEventCount(player, eventType);
        for (String id : VillageAchievementPolicy.eventMilestones(eventType, count)) award(player, id);
    }

    public static void recordVillagerMurder(ServerPlayer player, VillageSavedData.Village village) {
        if (player == null || village == null) return;
        CompoundTag tag = player.getPersistentData();
        int count = Math.min(1_000_000, Math.max(0, tag.getInt(MURDER_COUNT)) + 1);
        tag.putInt(MURDER_COUNT, count);
        for (String id : VillageAchievementPolicy.murderMilestones(count)) award(player, id);
        if (village.getReputation(player.getUUID()) <= 0) award(player, "black_mark");
    }

    private static int incrementEventCount(ServerPlayer player, String eventType) {
        if (eventType == null || eventType.isBlank()) return 0;
        CompoundTag playerTag = player.getPersistentData();
        CompoundTag counts = playerTag.getCompound(EVENT_COUNTS);
        int next = Math.min(1_000_000, Math.max(0, counts.getInt(eventType)) + 1);
        counts.putInt(eventType, next);
        playerTag.put(EVENT_COUNTS, counts);
        return next;
    }

    private static void rememberEventType(ServerPlayer player, CompoundTag tag, String eventType) {
        if (eventType == null || eventType.isBlank()) return;
        ListTag types = tag.getList(EVENT_TYPES, Tag.TAG_STRING);
        for (int i = 0; i < types.size(); i++) {
            if (eventType.equals(types.getString(i))) return;
        }
        if (types.size() < 16) types.add(StringTag.valueOf(eventType));
        tag.put(EVENT_TYPES, types);
        for (String id : VillageAchievementPolicy.eventVarietyMilestones(types.size())) award(player, id);
    }

    private static int rememberVillage(CompoundTag tag, String key, String villageId, int limit) {
        if (villageId == null || villageId.isBlank()) return 0;
        ListTag villages = tag.getList(key, Tag.TAG_STRING);
        for (int i = 0; i < villages.size(); i++) {
            if (villageId.equals(villages.getString(i))) return villages.size();
        }
        if (villages.size() >= limit) villages.remove(0);
        villages.add(StringTag.valueOf(villageId));
        tag.put(key, villages);
        return villages.size();
    }

    private static boolean containsVillage(CompoundTag tag, String key, String villageId) {
        ListTag villages = tag.getList(key, Tag.TAG_STRING);
        for (int i = 0; i < villages.size(); i++) {
            if (villageId.equals(villages.getString(i))) return true;
        }
        return false;
    }

    private static String categoryFor(String id) {
        return switch (id) {
            case "first_friend", "trusted_resident", "village_hero", "outcast",
                    "hero_of_three_villages", "legend_of_five_villages", "redemption_legendary" -> "reputation";
            case "first_order", "three_orders", "five_orders", "ten_orders", "twenty_five_orders",
                    "fifty_orders", "helper_three_villages", "helper_ten_villages" -> "orders";
            case "cat_rescuer", "cat_collector", "dog_friend", "missing_neighbor",
                    "golem_doctor", "green_thumb", "bread_basket" -> "care";
            case "firefighter", "firefighter_veteran", "caravan_friend", "trader_returned",
                    "traveler_guide", "village_defender", "village_defender_veteran",
                    "event_variety_five", "event_variety_all" -> "events";
            case "murderer_hidden", "serial_killer_hidden", "black_mark" -> "secrets";
            default -> "";
        };
    }

    private static void award(ServerPlayer player, String id) {
        MinecraftServer server = player == null ? null : player.getServer();
        if (server == null) return;
        awardOne(server, player, "root");
        String category = categoryFor(id);
        if (!category.isEmpty()) awardOne(server, player, category);
        awardOne(server, player, id);
    }

    private static void awardOne(MinecraftServer server, ServerPlayer player, String id) {
        Advancement advancement = server.getAdvancements().getAdvancement(
                new ResourceLocation(VillageReputation.MOD_ID, id));
        if (advancement != null) player.getAdvancements().award(advancement, CRITERION);
    }

    private VillageAchievements() {}
}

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
    private static final String CRITERION = "unlock";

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

    /** Called only after a resident order or personal request has really been completed. */
    public static void recordQuestCompletion(ServerPlayer player) {
        if (player == null) return;
        CompoundTag tag = player.getPersistentData();
        int count = Math.min(1_000_000, Math.max(0, tag.getInt(QUEST_COUNT)) + 1);
        tag.putInt(QUEST_COUNT, count);
        for (String id : VillageAchievementPolicy.questMilestones(count)) award(player, id);
    }

    /** A player-caused death is counted, but an explicitly recognized self-defence kill is not. */
    public static void recordVillagerMurder(ServerPlayer player, VillageSavedData.Village village) {
        if (player == null || village == null) return;
        CompoundTag tag = player.getPersistentData();
        int count = Math.min(1_000_000, Math.max(0, tag.getInt(MURDER_COUNT)) + 1);
        tag.putInt(MURDER_COUNT, count);
        for (String id : VillageAchievementPolicy.murderMilestones(count)) award(player, id);
        if (village.getReputation(player.getUUID()) <= 0) award(player, "black_mark");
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

    private static void award(ServerPlayer player, String advancementId) {
        MinecraftServer server = player.getServer();
        if (server == null) return;
        if (!"root".equals(advancementId)) awardOne(server, player, "root");
        awardOne(server, player, advancementId);
    }

    private static void awardOne(MinecraftServer server, ServerPlayer player, String advancementId) {
        Advancement advancement = server.getAdvancements().getAdvancement(
                new ResourceLocation(VillageReputation.MOD_ID, advancementId));
        if (advancement != null) player.getAdvancements().award(advancement, CRITERION);
    }

    private VillageAchievements() {}
}

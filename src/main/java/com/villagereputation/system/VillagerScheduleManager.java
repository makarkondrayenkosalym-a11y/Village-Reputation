package com.villagereputation.system;

import com.villagereputation.data.VillageSavedData;
import com.villagereputation.villagers.VillagerPersonality;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.Villager;

import java.util.Locale;

/**
 * Applies the routine overlay for a single registered villager.
 *
 * Kept separate from VillageSystems so daily-life logic can grow without
 * making the already large event coordinator even more monolithic.
 */
public final class VillagerScheduleManager {
    public static void update(ServerLevel level, VillageSavedData.Village village, Villager villager) {
        if (level == null || village == null || villager == null || !villager.isAlive()) return;

        CompoundTag tag = villager.getPersistentData();
        String role = tag.getString("vr_job_role");
        String profession = role.isBlank()
                ? String.valueOf(villager.getVillagerData().getProfession())
                : "village_reputation:" + role;
        boolean hasFamily = tag.hasUUID("vr_partner") || village.hasFamily(villager.getUUID());
        VillagerSchedulePolicy.Schedule schedule = VillagerSchedulePolicy.at(
                level.getDayTime(), villager.isBaby(), profession,
                VillagerPersonality.sociability(villager), hasFamily);

        String activity = schedule.activity().name().toLowerCase(Locale.ROOT);
        if (!activity.equals(tag.getString("vr_schedule_activity"))) {
            tag.putString("vr_schedule_activity", activity);
            tag.putLong("vr_schedule_changed_at", level.getGameTime());
        }
        if (!schedule.task().equals(tag.getString("vr_schedule_task"))) {
            tag.putString("vr_schedule_task", schedule.task());
        }
    }

    private VillagerScheduleManager() {}
}

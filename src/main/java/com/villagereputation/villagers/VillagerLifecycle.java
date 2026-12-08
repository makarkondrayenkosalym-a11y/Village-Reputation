package com.villagereputation.villagers;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.Villager;

import java.util.Random;
import java.util.UUID;

public final class VillagerLifecycle {
    public static final int ELDER_AGE = 65;
    private static final long TICKS_PER_YEAR = 24000L * 10L;

    public static void initialize(Villager villager, long gameTime) {
        CompoundTag tag = villager.getPersistentData();
        if (tag.getBoolean("vr_age_initialized")) return;

        Random random = new Random(seed(villager.getUUID()));
        int age = villager.isBaby() ? random.nextInt(2) : 18 + random.nextInt(43);
        int lifespan = 75 + random.nextInt(31);
        tag.putInt("vr_age_years", age);
        tag.putInt("vr_life_expectancy", lifespan);
        tag.putLong("vr_age_last_tick", gameTime);
        tag.putBoolean("vr_age_initialized", true);
    }

    public static void initializeNewborn(Villager villager, long gameTime) {
        CompoundTag tag = villager.getPersistentData();
        tag.putInt("vr_age_years", 0);
        tag.putInt("vr_life_expectancy", 75 + new Random(seed(villager.getUUID())).nextInt(31));
        tag.putLong("vr_age_last_tick", gameTime);
        tag.putBoolean("vr_age_initialized", true);
    }

    public static int updateAge(Villager villager, ServerLevel level) {
        initialize(villager, level.getGameTime());
        CompoundTag tag = villager.getPersistentData();
        long lastTick = tag.getLong("vr_age_last_tick");
        long elapsed = Math.max(0L, level.getGameTime() - lastTick);
        long yearsElapsed = elapsed / TICKS_PER_YEAR;
        if (yearsElapsed > 0) {
            int age = Math.min(150, tag.getInt("vr_age_years") + (int) Math.min(150L, yearsElapsed));
            tag.putInt("vr_age_years", age);
            tag.putLong("vr_age_last_tick", lastTick + yearsElapsed * TICKS_PER_YEAR);
        }
        return tag.getInt("vr_age_years");
    }

    public static int lifeExpectancy(Villager villager) {
        initialize(villager, villager.level().getGameTime());
        return villager.getPersistentData().getInt("vr_life_expectancy");
    }

    private static long seed(UUID id) {
        return id.getMostSignificantBits() ^ Long.rotateLeft(id.getLeastSignificantBits(), 19);
    }

    private VillagerLifecycle() {}
}

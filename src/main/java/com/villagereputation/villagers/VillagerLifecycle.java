package com.villagereputation.villagers;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.Villager;

import java.util.Random;
import java.util.UUID;

public final class VillagerLifecycle {
    public static final int ELDER_AGE = 65;
    public static final int ADULT_AGE = 18;
    /** Children reach the mod's adult age in about 36 Minecraft days. */
    public static final long CHILD_TICKS_PER_YEAR = 24000L * 2L;
    /** Adult aging remains slow so the village does not lose residents too quickly. */
    public static final long TICKS_PER_YEAR = 24000L * 20L;
    private static final int AGE_SCALE_VERSION = 2;

    public record AgeProgress(int age, long remainingTicks) {}

    public static void initialize(Villager villager, long gameTime) {
        CompoundTag tag = villager.getPersistentData();
        if (tag.getBoolean("vr_age_initialized")) return;

        Random random = new Random(seed(villager.getUUID()));
        int age = villager.isBaby() ? random.nextInt(2) : 18 + random.nextInt(43);
        int lifespan = 75 + random.nextInt(31);
        tag.putInt("vr_age_years", age);
        tag.putInt("vr_life_expectancy", lifespan);
        tag.putLong("vr_age_last_tick", gameTime);
        tag.putInt("vr_age_scale_version", AGE_SCALE_VERSION);
        tag.putBoolean("vr_age_initialized", true);
    }

    public static void initializeNewborn(Villager villager, long gameTime) {
        CompoundTag tag = villager.getPersistentData();
        tag.putInt("vr_age_years", 0);
        tag.putInt("vr_life_expectancy", 75 + new Random(seed(villager.getUUID())).nextInt(31));
        tag.putLong("vr_age_last_tick", gameTime);
        tag.putInt("vr_age_scale_version", AGE_SCALE_VERSION);
        tag.putBoolean("vr_age_initialized", true);
    }

    public static int updateAge(Villager villager, ServerLevel level) {
        initialize(villager, level.getGameTime());
        CompoundTag tag = villager.getPersistentData();
        long now = level.getGameTime();
        long lastTick = tag.getLong("vr_age_last_tick");
        int age = Math.max(0, tag.getInt("vr_age_years"));

        // Older saves used the adult 20-day scale for everybody. Apply only
        // fully elapsed legacy years, then start the faster child scale now.
        // This avoids suddenly aging old children by many years after updating.
        if (tag.getInt("vr_age_scale_version") < AGE_SCALE_VERSION) {
            long legacyElapsed = Math.max(0L, now - lastTick);
            age = Math.min(150, age + yearsElapsed(legacyElapsed));
            tag.putInt("vr_age_years", age);
            long preservedAdultProgress = age >= ADULT_AGE
                    ? legacyElapsed % TICKS_PER_YEAR : 0L;
            tag.putLong("vr_age_last_tick", now - preservedAdultProgress);
            tag.putInt("vr_age_scale_version", AGE_SCALE_VERSION);
            lastTick = now - preservedAdultProgress;
        }

        long elapsed = Math.max(0L, now - lastTick);
        AgeProgress progress = advanceAge(age, elapsed);
        if (progress.age() != age || progress.remainingTicks() != elapsed) {
            tag.putInt("vr_age_years", progress.age());
            tag.putLong("vr_age_last_tick", now - progress.remainingTicks());
        }
        return progress.age();
    }

    /**
     * Advances children at one year per two Minecraft days until 18, then
     * switches to the original one year per twenty days for adult longevity.
     */
    public static AgeProgress advanceAge(int currentAge, long elapsedTicks) {
        int age = Math.max(0, Math.min(150, currentAge));
        long remaining = Math.max(0L, elapsedTicks);

        if (age < ADULT_AGE) {
            long yearsUntilAdult = ADULT_AGE - age;
            long childTimeNeeded = yearsUntilAdult * CHILD_TICKS_PER_YEAR;
            long childTimeApplied = Math.min(remaining, childTimeNeeded);
            long childYears = childTimeApplied / CHILD_TICKS_PER_YEAR;
            age += (int) childYears;
            remaining -= childYears * CHILD_TICKS_PER_YEAR;
            if (age < ADULT_AGE) return new AgeProgress(age, remaining);
        }

        long adultYears = Math.min(150L - age, remaining / TICKS_PER_YEAR);
        age += (int) adultYears;
        remaining -= adultYears * TICKS_PER_YEAR;
        return new AgeProgress(age, remaining);
    }

    /** Adult-age elapsed time, retained for compatibility and policy tests. */
    public static int yearsElapsed(long elapsedTicks) {
        return (int) Math.min(150L, Math.max(0L, elapsedTicks) / TICKS_PER_YEAR);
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

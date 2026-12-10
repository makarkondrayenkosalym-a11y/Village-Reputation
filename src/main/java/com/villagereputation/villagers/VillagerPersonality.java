package com.villagereputation.villagers;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.npc.Villager;

import java.util.UUID;
import java.util.Random;

public final class VillagerPersonality {
    private static final String INITIALIZED = "vr_personality_initialized";
    private static final String MEMORIES = "vr_player_memories";

    public static void initialize(Villager villager) {
        CompoundTag data = villager.getPersistentData();
        if (data.getBoolean(INITIALIZED)) return;

        long seed = villager.getUUID().getMostSignificantBits()
                ^ Long.rotateLeft(villager.getUUID().getLeastSignificantBits(), 17);
        Random random = new Random(seed);
        data.putInt("vr_friendliness", random.nextInt(101));
        data.putInt("vr_bravery", random.nextInt(101));
        data.putInt("vr_sociability", random.nextInt(101));
        data.putInt("vr_diligence", random.nextInt(101));
        data.putBoolean(INITIALIZED, true);
    }

    public static int friendliness(Villager villager) {
        initialize(villager);
        return villager.getPersistentData().getInt("vr_friendliness");
    }

    public static int bravery(Villager villager) {
        initialize(villager);
        return villager.getPersistentData().getInt("vr_bravery");
    }

    public static int sociability(Villager villager) {
        initialize(villager);
        return villager.getPersistentData().getInt("vr_sociability");
    }

    public static int diligence(Villager villager) {
        initialize(villager);
        return villager.getPersistentData().getInt("vr_diligence");
    }

    public static void remember(Villager villager, UUID playerId, int change) {
        CompoundTag root = villager.getPersistentData();
        CompoundTag memories = root.getCompound(MEMORIES);
        String key = playerId.toString();
        int previous = memories.contains(key) ? memories.getInt(key) : 50;
        long updated = (long) previous + change;
        memories.putInt(key, (int) Math.max(0L, Math.min(100L, updated)));
        root.put(MEMORIES, memories);
    }

    public static int trust(Villager villager, UUID playerId) {
        CompoundTag memories = villager.getPersistentData().getCompound(MEMORIES);
        String key = playerId.toString();
        return memories.contains(key)
                ? Math.max(0, Math.min(100, memories.getInt(key))) : 50;
    }

    private VillagerPersonality() {}
}

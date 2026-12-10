package com.villagereputation.system;

import java.util.List;

/** Deterministic role limits and work windows for custom village workers. */
public final class VillageJobPolicy {
    public static final String MINER = "miner";
    public static final String FORESTER = "forester";
    public static final String BUILDER = "builder";
    private static final List<String> ROLES = List.of(MINER, FORESTER, BUILDER);

    public static List<String> roles() { return ROLES; }
    public static boolean isValidRole(String role) { return role != null && ROLES.contains(role); }

    /** Villages below six residents keep all adults available for ordinary work. */
    public static int slotsPerRole(int population) {
        if (population < 6) return 0;
        return population >= 18 ? 2 : 1;
    }

    /** Morning and late-morning shifts leave meeting and leisure windows undisturbed. */
    public static boolean isWorkTime(long dayTime) {
        long time = Math.floorMod(dayTime, 24000L);
        return (time >= 2000L && time < 9000L) || (time >= 11000L && time < 12000L);
    }

    public static boolean shouldDeliver(int occupiedSlots, int totalItems, boolean workTime) {
        return !workTime || occupiedSlots >= 7 || totalItems >= 64;
    }

    private VillageJobPolicy() {}
}

package com.villagereputation.system;

import java.util.List;

/** Deterministic role limits, work windows and safe worker-task limits. */
public final class VillageJobPolicy {
    public static final String MINER = "miner";
    public static final String FORESTER = "forester";
    public static final String BUILDER = "builder";
    public static final String HUNTER = "hunter";
    public static final String SHEPHERD = "shepherd";
    public static final int MAX_MINERS_PER_VILLAGE = 2;
    public static final int NEW_WORKER_MIN_POPULATION = 10;
    public static final int HUNTER_SEARCH_INTERVAL_TICKS = 100;
    public static final int HUNTER_VILLAGE_RADIUS = 40;
    public static final int HUNTER_LOCAL_RADIUS = 24;
    public static final int HUNTER_PATROL_MIN_RADIUS = 18;
    public static final int HUNTER_PATROL_MAX_RADIUS = 36;
    public static final int HUNTER_PATROL_SEARCH_ATTEMPTS = 96;
    public static final long HUNTER_PATROL_INTERVAL_TICKS = 1_800L;
    public static final int HUNTER_PATROL_WAIT_TICKS = 120;
    public static final int MINER_MIN_DEPTH = 4;
    public static final int MINER_MAX_DEPTH = 10;
    public static final int MINER_SITE_MIN_RADIUS = 44;
    public static final int MINER_SITE_MAX_RADIUS = 72;
    public static final int MINER_MAX_GALLERY_STEPS = 80;
    public static final int MINER_MAX_ROUTE_CELLS =
            MINER_MAX_DEPTH + MINER_MAX_GALLERY_STEPS + 1;
    public static final int MINER_MAX_BLOCKS_PER_TRIP = 64;
    public static final int MINER_SITE_SEPARATION = 36;
    public static final int MINER_LOCAL_SITE_RADIUS = 6;
    public static final int MINER_SITE_RETRY_INTERVAL_TICKS = 200;
    public static final int MINER_MINE_COOLDOWN_TICKS = 20;
    public static final int FORESTER_PLANT_INTERVAL_TICKS = 600;
    public static final int FORESTER_MIN_TREE_DISTANCE = 8;
    public static final int FORESTER_MAX_PLANT_DISTANCE = 40;
    public static final int MINER_TORCH_INTERVAL = 2;
    public static final int MINER_TORCH_STARTER_SUPPLY = 64;
    public static final int MINER_MAX_ORE_VEIN_BLOCKS = 8;
    public static final int MINER_ENTRANCE_WIDTH = 3;
    public static final int MINER_ENTRANCE_HEIGHT = 3;
    public static final int FORESTER_CHOP_INTERVAL_TICKS = 20;
    public static final int MINER_MIN_SOIL_BLOCKS = 2;
    public static final int MINER_MIN_STONE_BLOCKS = 1;
    public static final int MINER_MAX_EMPTY_STEPS = 1;
    public static final int MIN_TREE_LOGS = 2;
    public static final int MAX_TREE_LOGS = 48;
    private static final List<String> ROLES =
            List.of(MINER, FORESTER, BUILDER, HUNTER, SHEPHERD);

    public static List<String> roles() { return ROLES; }
    public static boolean isValidRole(String role) { return role != null && ROLES.contains(role); }

    /** Villages below six residents keep all adults available for ordinary work. */
    public static int slotsPerRole(int population) {
        if (population < 6) return 0;
        return population >= 18 ? 2 : 1;
    }

    /** The village may keep one mine per miner, with an absolute cap of two. */
    public static int slotsForRole(String role, int population) {
        int slots = slotsPerRole(population);
        if ((HUNTER.equals(role) || SHEPHERD.equals(role))
                && population < NEW_WORKER_MIN_POPULATION) return 0;
        if (SHEPHERD.equals(role)) return Math.min(1, slots);
        return MINER.equals(role) ? Math.min(MAX_MINERS_PER_VILLAGE, slots) : slots;
    }

    /** A mine is only created when its stair route reaches real stone after soil. */
    public static boolean isValidMinePlan(int depth, int soilBlocks,
                                          int stoneBlocks, int emptySteps) {
        return depth >= MINER_MIN_DEPTH && depth <= MINER_MAX_DEPTH
                && soilBlocks >= MINER_MIN_SOIL_BLOCKS
                && stoneBlocks >= MINER_MIN_STONE_BLOCKS
                && emptySteps >= 0 && emptySteps <= MINER_MAX_EMPTY_STEPS;
    }

    /** Keep a hunter's scouting route outside homes but inside the village work radius. */
    public static boolean isHunterPatrolArea(double distanceSquared) {
        return distanceSquared >= (long) HUNTER_PATROL_MIN_RADIUS * HUNTER_PATROL_MIN_RADIUS
                && distanceSquared <= (long) HUNTER_PATROL_MAX_RADIUS * HUNTER_PATROL_MAX_RADIUS;
    }

    /** Keep forestry outside the dense POI ring but within the forester's work area. */
    public static boolean isForesterTreeInWorkArea(double distanceSquared) {
        return distanceSquared >= (long) FORESTER_MIN_TREE_DISTANCE * FORESTER_MIN_TREE_DISTANCE
                && distanceSquared <= 48L * 48L;
    }

    /** Plant only where the grown tree remains inside the worker's harvest range. */
    public static boolean isForesterPlantingArea(double distanceSquared) {
        return distanceSquared >= (long) FORESTER_MIN_TREE_DISTANCE * FORESTER_MIN_TREE_DISTANCE
                && distanceSquared <= (long) FORESTER_MAX_PLANT_DISTANCE * FORESTER_MAX_PLANT_DISTANCE;
    }

    /** Oversized connected log structures are left intact rather than partially felled. */
    public static boolean isHarvestableTree(int logCount) {
        return logCount >= MIN_TREE_LOGS && logCount <= MAX_TREE_LOGS;
    }

    /** A mine site must be outside the dense residential/POI ring. */
    public static boolean isMineSiteFarEnough(int distanceSquared) {
        return distanceSquared >= MINER_SITE_MIN_RADIUS * MINER_SITE_MIN_RADIUS;
    }

    /** Keep two assigned miners at separate permanent work zones. */
    public static boolean isMineSiteSeparated(double distanceSquared) {
        return distanceSquared >= (long) MINER_SITE_SEPARATION * MINER_SITE_SEPARATION;
    }

    /** Light the shaft every few cells and at its working face. */
    public static boolean shouldPlaceMineTorch(int routeIndex, int routeSize) {
        return routeIndex > 0 && routeSize > 1
                && (routeIndex % MINER_TORCH_INTERVAL == 0 || routeIndex == routeSize - 1);
    }

    /** Keep each trip finite so miners regularly return to deposit their cargo. */
    public static boolean shouldEndMineTrip(int minedBlocks) {
        return minedBlocks >= MINER_MAX_BLOCKS_PER_TRIP;
    }

    /** Miners and foresters keep their attention on work during their scheduled shifts. */
    public static boolean shouldPrioritizeWorkOverConversation(String role, long dayTime) {
        return isValidRole(role) && isWorkTime(dayTime);
    }

    /** Active field workers and builders need responsive work ticks. */
    public static boolean shouldRunFrequentWorkerTick(String role) {
        return MINER.equals(role) || FORESTER.equals(role) || BUILDER.equals(role)
                || HUNTER.equals(role) || SHEPHERD.equals(role);
    }

    /** Daytime and evening shifts leave meeting and leisure windows undisturbed. */
    public static boolean isWorkTime(long dayTime) {
        long time = Math.floorMod(dayTime, 24000L);
        // Vanilla villagers begin their meeting activity at 15:00; do not keep
        // custom workers on shift during that social window.
        // Workers keep their assigned route and avoid village meetings until 22:00.
        return time >= 2000L && time < 16000L;
    }

    public static boolean shouldDeliver(int occupiedSlots, int totalItems, boolean workTime) {
        return !workTime || occupiedSlots >= 7 || totalItems >= 64;
    }

    private VillageJobPolicy() {}
}

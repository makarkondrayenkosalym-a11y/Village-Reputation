package com.villagereputation.system;

/**
 * Predictable village expansion pacing. A five-building cycle reserves three
 * slots for homes, one for a working building and one for a village landmark.
 */
public final class VillageExpansionPolicy {
    public static final long EXPANSION_INTERVAL_TICKS = 48_000L; // two Minecraft days
    public static final int MAX_ADDITIONAL_BUILDINGS = 80;
    public static final int PLACEMENT_ATTEMPTS = 96;
    public static final int BUILDER_BLOCKS_PER_TICK = 48;
    public static final int BUILDER_BLOCKS_INSPECTED_PER_TICK = 320;

    public enum BuildingPlan {
        HOUSE,
        WORKPLACE,
        LANDMARK
    }

    public enum Landmark {
        FOUNTAIN,
        HAY_STACK
    }

    public static BuildingPlan planForBuilding(int completedBuildingCount) {
        return switch (Math.floorMod(completedBuildingCount, 5)) {
            case 0, 1, 3 -> BuildingPlan.HOUSE;
            case 2 -> BuildingPlan.WORKPLACE;
            default -> BuildingPlan.LANDMARK;
        };
    }

    /** Alternate the two decorative/resource features across consecutive cycles. */
    public static Landmark landmarkForBuilding(int completedBuildingCount) {
        return Math.floorMod(Math.floorDiv(completedBuildingCount, 5), 2) == 0
                ? Landmark.FOUNTAIN : Landmark.HAY_STACK;
    }

    private VillageExpansionPolicy() {}
}

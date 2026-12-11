package com.villagereputation.system;

/** The mayor's building permit is bought with reputation and emeralds, not quest history. */
public final class VillageBuildingPermitPolicy {
    public static final int MIN_REPUTATION_EXCLUSIVE = 60;
    public static final int EMERALD_COST = 10;

    public static boolean canPurchasePermit(int reputation, int emeralds) {
        return reputation > MIN_REPUTATION_EXCLUSIVE && emeralds >= EMERALD_COST;
    }

    private VillageBuildingPermitPolicy() {}
}

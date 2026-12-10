package com.villagereputation.system;

/**
 * Pure transfer rules for regional settlement logistics.
 * Transfers redistribute stored goods; they never create stock.
 */
public final class VillageTradePolicy {
    public static int transferAmount(int sourceStock, int targetStock,
                                     int sourceReserve, int targetDesired,
                                     int maximumTransfer) {
        int source = Math.max(0, sourceStock);
        int target = Math.max(0, targetStock);
        int reserve = Math.max(0, sourceReserve);
        int desired = Math.max(0, targetDesired);
        int limit = Math.max(0, maximumTransfer);
        if (limit == 0 || source <= reserve || target >= desired || source <= target) return 0;

        int surplus = source - reserve;
        int deficit = desired - target;
        int balancingAmount = (source - target) / 2;
        return Math.max(0, Math.min(limit, Math.min(surplus, Math.min(deficit, balancingAmount))));
    }

    public static boolean hasActiveCaravan(String caravanId) {
        return caravanId != null && !caravanId.isBlank();
    }

    private VillageTradePolicy() {}
}

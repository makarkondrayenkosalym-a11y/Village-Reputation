package com.villagereputation.system;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VillageBuildingPermitPolicyTest {
    @Test
    void permitCanBePurchasedWithoutCompletingAnyVillageQuest() {
        // Quest completion is intentionally not an input to this policy.
        assertTrue(VillageBuildingPermitPolicy.canPurchasePermit(61, 10));
        assertTrue(VillageBuildingPermitPolicy.canPurchasePermit(100, 64));
    }

    @Test
    void reputationMustBeGreaterThanSixty() {
        assertFalse(VillageBuildingPermitPolicy.canPurchasePermit(60, 10));
        assertFalse(VillageBuildingPermitPolicy.canPurchasePermit(0, 64));
    }

    @Test
    void tenEmeraldsAreStillRequired() {
        assertFalse(VillageBuildingPermitPolicy.canPurchasePermit(61, 9));
        assertTrue(VillageBuildingPermitPolicy.canPurchasePermit(61, 10));
    }
}

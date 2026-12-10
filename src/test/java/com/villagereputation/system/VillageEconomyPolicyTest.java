package com.villagereputation.system;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class VillageEconomyPolicyTest {
    @Test
    void foodRequirementRoundsUpByGroupsOfFour() {
        assertEquals(0, VillageEconomyPolicy.dailyFoodRequired(0));
        assertEquals(1, VillageEconomyPolicy.dailyFoodRequired(1));
        assertEquals(1, VillageEconomyPolicy.dailyFoodRequired(4));
        assertEquals(2, VillageEconomyPolicy.dailyFoodRequired(5));
        assertEquals(5, VillageEconomyPolicy.dailyFoodRequired(20));
    }

    @Test
    void farmersAndFoodSpecialistsProduceSharedRations() {
        assertEquals(6, VillageEconomyPolicy.dailyFoodProduction(20, 2, 2, 50));
        assertEquals(3, VillageEconomyPolicy.dailyFoodProduction(20, 1, 1, 50));
    }

    @Test
    void diligenceImprovesFarmOutput() {
        assertEquals(4, VillageEconomyPolicy.dailyFoodProduction(20, 2, 0, 50));
        assertEquals(6, VillageEconomyPolicy.dailyFoodProduction(20, 2, 0, 75));
    }

    @Test
    void productionCannotExceedTwoUnitsPerResident() {
        assertEquals(10, VillageEconomyPolicy.dailyFoodProduction(5, 20, 20, 100));
        assertEquals(0, VillageEconomyPolicy.dailyFoodProduction(0, 10, 10, 100));
    }

    @Test
    void negativeInputsCannotCreateNegativeProduction() {
        assertEquals(0, VillageEconomyPolicy.dailyFoodProduction(10, -4, -2, -20));
    }

    @Test
    void wheatMustBeProcessedInGroupsOfThreeBeforeBecomingBread() {
        assertEquals(0, VillageEconomyPolicy.breadFromWheat(-1));
        assertEquals(0, VillageEconomyPolicy.breadFromWheat(2));
        assertEquals(1, VillageEconomyPolicy.breadFromWheat(3));
        assertEquals(2, VillageEconomyPolicy.breadFromWheat(8));
    }

    @Test
    void booksRequirePaperAndLeatherMaterials() {
        assertEquals(0, VillageEconomyPolicy.booksFromMaterials(2, 10));
        assertEquals(0, VillageEconomyPolicy.booksFromMaterials(12, 0));
        assertEquals(2, VillageEconomyPolicy.booksFromMaterials(8, 2));
        assertEquals(0, VillageEconomyPolicy.booksFromMaterials(-3, 5));
    }

    @Test
    void storedFoodCannotHideAProductionDeficitForever() {
        assertEquals(new VillageEconomyPolicy.FoodOutcome(-2, 0, -1),
                VillageEconomyPolicy.dailyFoodOutcome(0, 2, 2));
        assertEquals(new VillageEconomyPolicy.FoodOutcome(2, 0, 1),
                VillageEconomyPolicy.dailyFoodOutcome(2, 2, 2));
        assertEquals(new VillageEconomyPolicy.FoodOutcome(4, 0, 2),
                VillageEconomyPolicy.dailyFoodOutcome(4, 2, 2));
        assertEquals(new VillageEconomyPolicy.FoodOutcome(-6, -1, -5),
                VillageEconomyPolicy.dailyFoodOutcome(2, 2, 1));
    }

    @Test
    void largeInputsCannotOverflowStockOrFoodCalculations() {
        assertEquals(536870912, VillageEconomyPolicy.dailyFoodRequired(Integer.MAX_VALUE));
        assertEquals(VillageEconomyPolicy.MAX_STOCK_PER_ITEM,
                VillageEconomyPolicy.addToStock(Integer.MAX_VALUE, Integer.MAX_VALUE));
        assertEquals(VillageEconomyPolicy.MAX_STOCK_PER_ITEM,
                VillageEconomyPolicy.addToStock(Integer.MAX_VALUE, -1));
        assertEquals(new VillageEconomyPolicy.FoodOutcome(-18, -3, -15),
                VillageEconomyPolicy.dailyFoodOutcome(0, Integer.MAX_VALUE, 0));
    }

    @Test
    void stockIsCappedAndNeverReducedByNegativeAdds() {
        assertEquals(100, VillageEconomyPolicy.addToStock(90, 10));
        assertEquals(4096, VillageEconomyPolicy.addToStock(4090, 20));
        assertEquals(12, VillageEconomyPolicy.addToStock(12, -5));
    }

    @Test
    void housesAcceptAnySinglePlankOrLogTypeAndTwentyStoneUnits() {
        assertNotNull(VillageEconomyPolicy.houseMaterialCost(
                java.util.Map.of("minecraft:spruce_planks", 20), java.util.Map.of(), 0, 20));
        assertNotNull(VillageEconomyPolicy.houseMaterialCost(
                java.util.Map.of(), java.util.Map.of("minecraft:birch_log", 20), 20, 0));
        assertNull(VillageEconomyPolicy.houseMaterialCost(
                java.util.Map.of("minecraft:oak_planks", 10, "minecraft:spruce_planks", 10),
                java.util.Map.of(), 20, 0));
        assertNull(VillageEconomyPolicy.houseMaterialCost(
                java.util.Map.of("minecraft:oak_planks", 20), java.util.Map.of(), 19, 0));
        assertNull(VillageEconomyPolicy.houseMaterialCost(
                java.util.Map.of(), java.util.Map.of("minecraft:oak_log", 19), 20, 0));
    }

    @Test
    void houseCostPrefersPlanksAndAllowsStoneAndCobblestoneTogether() {
        assertEquals(new VillageEconomyPolicy.HouseMaterialCost(
                "minecraft:birch_planks", 10, 10),
                VillageEconomyPolicy.houseMaterialCost(
                        java.util.Map.of("minecraft:birch_planks", 20),
                        java.util.Map.of("minecraft:oak_log", 30), 10, 10));
        assertEquals(new VillageEconomyPolicy.HouseMaterialCost(
                "minecraft:oak_log", 0, 20),
                VillageEconomyPolicy.houseMaterialCost(
                        java.util.Map.of(), java.util.Map.of("minecraft:oak_log", 20), 10, 20));
    }

    @Test
    void virtualAndPhysicalStorageStockIsSeparatedBeforeSpending() {
        assertEquals(6, VillageEconomyPolicy.virtualStockAvailable(10, 4));
        assertEquals(0, VillageEconomyPolicy.virtualStockAvailable(5, 9));
        assertEquals(0, VillageEconomyPolicy.storageWithdrawalRequired(10, 4, 5));
        assertEquals(2, VillageEconomyPolicy.storageWithdrawalRequired(10, 4, 8));
        assertEquals(3, VillageEconomyPolicy.storageWithdrawalRequired(10, 20, 3));
        assertEquals(-1, VillageEconomyPolicy.storageWithdrawalRequired(4, 2, 5));
        assertEquals(-1, VillageEconomyPolicy.storageWithdrawalRequired(10, 10, 0));
    }

    @Test
    void storageCapTracksOnlyThePhysicalQuantityActuallyCredited() {
        assertEquals(6, VillageEconomyPolicy.acceptedStorageDeposit(4090, 20));
        assertEquals(0, VillageEconomyPolicy.acceptedStorageDeposit(4096, 20));
        assertEquals(20, VillageEconomyPolicy.acceptedStorageDeposit(100, 20));
        assertEquals(6, VillageEconomyPolicy.accountedStorageLoss(6, 20));
        assertEquals(0, VillageEconomyPolicy.accountedStorageLoss(0, 20));
        assertEquals(1, VillageEconomyPolicy.accountedStorageLoss(2, 1));
    }

    @Test
    void chestInventoryChangesUpdateAggregateStockWithoutNegativeCounts() {
        assertEquals(15, VillageEconomyPolicy.stockAfterStorageDelta(10, 5, 10));
        assertEquals(7, VillageEconomyPolicy.stockAfterStorageDelta(10, 8, 5));
        assertEquals(0, VillageEconomyPolicy.stockAfterStorageDelta(2, 8, 0));
        assertEquals(4096, VillageEconomyPolicy.stockAfterStorageDelta(4094, 0, 10));
        assertEquals(12, VillageEconomyPolicy.stockAfterStorageDelta(12, -5, 0));
    }

    @Test
    void scarceAndAbundantFoodStocksInfluenceTradePrices() {
        assertEquals(0.12D, VillageEconomyPolicy.stockPriceAdjustment(0), 0.0001D);
        assertEquals(0.0D, VillageEconomyPolicy.stockPriceAdjustment(12), 0.0001D);
        assertEquals(-0.04D, VillageEconomyPolicy.stockPriceAdjustment(24), 0.0001D);
        assertEquals(-0.20D, VillageEconomyPolicy.stockPriceAdjustment(100), 0.0001D);
    }
}

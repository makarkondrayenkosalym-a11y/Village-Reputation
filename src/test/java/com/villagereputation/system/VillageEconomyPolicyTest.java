package com.villagereputation.system;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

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
}

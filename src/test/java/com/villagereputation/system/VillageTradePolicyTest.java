package com.villagereputation.system;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class VillageTradePolicyTest {
    @Test
    void transfersOnlySurplusAndPreservesSourceReserve() {
        assertEquals(0, VillageTradePolicy.transferAmount(8, 0, 8, 16, 4));
        assertEquals(1, VillageTradePolicy.transferAmount(9, 0, 8, 16, 4));
        assertEquals(4, VillageTradePolicy.transferAmount(24, 0, 8, 16, 4));
    }

    @Test
    void transferMovesStocksTowardBalanceWithoutReversingTheSameItem() {
        int first = VillageTradePolicy.transferAmount(20, 4, 8, 16, 4);
        assertEquals(4, first);
        assertEquals(16, 20 - first);
        assertEquals(8, 4 + first);
        int second = VillageTradePolicy.transferAmount(16, 8, 8, 16, 4);
        assertEquals(4, second);
        assertEquals(12, 16 - second);
        assertEquals(12, 8 + second);
        assertEquals(0, VillageTradePolicy.transferAmount(12, 12, 8, 16, 4));
    }

    @Test
    void respectsTargetDemandAndMaximumTransfer() {
        assertEquals(2, VillageTradePolicy.transferAmount(40, 14, 8, 16, 4));
        assertEquals(3, VillageTradePolicy.transferAmount(40, 0, 8, 16, 3));
        assertEquals(0, VillageTradePolicy.transferAmount(40, 16, 8, 16, 4));
    }

    @Test
    void foodProcessingConsumptionAndCaravanTransferComposeWithoutCreatingStock() {
        int breadStock = VillageEconomyPolicy.addToStock(8,
                VillageEconomyPolicy.breadFromWheat(12));
        int consumed = Math.min(VillageEconomyPolicy.dailyFoodRequired(8), breadStock);
        int afterConsumption = breadStock - consumed;
        int transferred = VillageTradePolicy.transferAmount(afterConsumption, 0, 8, 16, 4);
        int sourceAfter = afterConsumption - transferred;
        int destinationAfter = transferred;

        assertEquals(8, sourceAfter);
        assertEquals(2, destinationAfter);
        assertEquals(12, sourceAfter + destinationAfter + consumed);
    }

    @Test
    void activeCaravanBlocksAnotherDispatchUntilItsEntityResolvesTheRoute() {
        assertEquals(true, VillageTradePolicy.hasActiveCaravan("trader-uuid"));
        assertEquals(false, VillageTradePolicy.hasActiveCaravan(""));
        assertEquals(false, VillageTradePolicy.hasActiveCaravan(null));
    }

    @Test
    void invalidNegativeInputsCannotCreateTransfers() {
        assertEquals(0, VillageTradePolicy.transferAmount(-5, 0, 0, 10, 4));
        assertEquals(0, VillageTradePolicy.transferAmount(10, -5, 20, 10, 4));
        assertEquals(0, VillageTradePolicy.transferAmount(10, 0, 0, 10, -1));
    }
}

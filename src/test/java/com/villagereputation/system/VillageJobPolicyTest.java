package com.villagereputation.system;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class VillageJobPolicyTest {
    @Test
    void roleListContainsOnlyTheFivePlannedWorkerTypes() {
        assertEquals(java.util.List.of("miner", "forester", "builder", "hunter", "shepherd"),
                VillageJobPolicy.roles());
        assertTrue(VillageJobPolicy.isValidRole(VillageJobPolicy.MINER));
        assertTrue(VillageJobPolicy.isValidRole(VillageJobPolicy.FORESTER));
        assertTrue(VillageJobPolicy.isValidRole(VillageJobPolicy.BUILDER));
        assertTrue(VillageJobPolicy.isValidRole(VillageJobPolicy.HUNTER));
        assertTrue(VillageJobPolicy.isValidRole(VillageJobPolicy.SHEPHERD));
        assertFalse(VillageJobPolicy.isValidRole("nitwit"));
        assertFalse(VillageJobPolicy.isValidRole(null));
    }

    @Test
    void workerCapScalesWithPopulationAndDoesNotHireIntoTinyVillages() {
        assertEquals(0, VillageJobPolicy.slotsPerRole(-1));
        assertEquals(0, VillageJobPolicy.slotsPerRole(5));
        assertEquals(1, VillageJobPolicy.slotsPerRole(6));
        assertEquals(1, VillageJobPolicy.slotsPerRole(17));
        assertEquals(2, VillageJobPolicy.slotsPerRole(18));
        assertEquals(2, VillageJobPolicy.slotsPerRole(200));
        assertEquals(0, VillageJobPolicy.slotsForRole(VillageJobPolicy.MINER, 5));
        assertEquals(1, VillageJobPolicy.slotsForRole(VillageJobPolicy.MINER, 17));
        assertEquals(VillageJobPolicy.MAX_MINERS_PER_VILLAGE,
                VillageJobPolicy.slotsForRole(VillageJobPolicy.MINER, 200));
        assertEquals(0, VillageJobPolicy.slotsForRole(VillageJobPolicy.HUNTER, 9));
        assertEquals(0, VillageJobPolicy.slotsForRole(VillageJobPolicy.SHEPHERD, 9));
        assertEquals(1, VillageJobPolicy.slotsForRole(VillageJobPolicy.HUNTER, 10));
        assertEquals(1, VillageJobPolicy.slotsForRole(VillageJobPolicy.SHEPHERD, 17));
        assertEquals(1, VillageJobPolicy.slotsForRole(VillageJobPolicy.SHEPHERD, 200));
        assertEquals(10, VillageJobPolicy.NEW_WORKER_MIN_POPULATION);
        assertEquals(100, VillageJobPolicy.HUNTER_SEARCH_INTERVAL_TICKS);
        assertEquals(40, VillageJobPolicy.HUNTER_VILLAGE_RADIUS);
        assertEquals(24, VillageJobPolicy.HUNTER_LOCAL_RADIUS);
        assertEquals(18, VillageJobPolicy.HUNTER_PATROL_MIN_RADIUS);
        assertEquals(36, VillageJobPolicy.HUNTER_PATROL_MAX_RADIUS);
        assertEquals(96, VillageJobPolicy.HUNTER_PATROL_SEARCH_ATTEMPTS);
        assertEquals(1_800L, VillageJobPolicy.HUNTER_PATROL_INTERVAL_TICKS);
        assertEquals(120, VillageJobPolicy.HUNTER_PATROL_WAIT_TICKS);
        assertTrue(VillageJobPolicy.isHunterPatrolArea(18L * 18L));
        assertTrue(VillageJobPolicy.isHunterPatrolArea(36L * 36L));
        assertFalse(VillageJobPolicy.isHunterPatrolArea(17L * 17L));
        assertFalse(VillageJobPolicy.isHunterPatrolArea(37L * 37L));
        assertEquals(6, VillageJobPolicy.MINER_LOCAL_SITE_RADIUS);
    }

    @Test
    void workHoursRespectTheMeetingAndLeisurePeriods() {
        assertFalse(VillageJobPolicy.isWorkTime(1999));
        assertTrue(VillageJobPolicy.isWorkTime(2000));
        assertTrue(VillageJobPolicy.isWorkTime(8999));
        assertTrue(VillageJobPolicy.isWorkTime(9000));
        assertTrue(VillageJobPolicy.isWorkTime(9999));
        assertTrue(VillageJobPolicy.isWorkTime(10999));
        assertTrue(VillageJobPolicy.isWorkTime(11000));
        assertTrue(VillageJobPolicy.isWorkTime(13999));
        assertTrue(VillageJobPolicy.isWorkTime(14000));
        assertTrue(VillageJobPolicy.isWorkTime(15999));
        assertFalse(VillageJobPolicy.isWorkTime(16000));
        assertTrue(VillageJobPolicy.isWorkTime(26000));
    }

    @Test
    void minersAndForestersCannotBePulledIntoConversationDuringWork() {
        assertTrue(VillageJobPolicy.shouldPrioritizeWorkOverConversation(VillageJobPolicy.MINER, 2000));
        assertTrue(VillageJobPolicy.shouldPrioritizeWorkOverConversation(VillageJobPolicy.FORESTER, 11000));
        assertTrue(VillageJobPolicy.shouldPrioritizeWorkOverConversation(VillageJobPolicy.MINER, 9000));
        assertTrue(VillageJobPolicy.shouldPrioritizeWorkOverConversation(VillageJobPolicy.MINER, 10000));
        assertTrue(VillageJobPolicy.shouldPrioritizeWorkOverConversation(VillageJobPolicy.FORESTER, 12000));
        assertTrue(VillageJobPolicy.shouldPrioritizeWorkOverConversation(VillageJobPolicy.FORESTER, 14000));
        assertTrue(VillageJobPolicy.shouldPrioritizeWorkOverConversation(VillageJobPolicy.BUILDER, 15999));
        assertFalse(VillageJobPolicy.shouldPrioritizeWorkOverConversation(VillageJobPolicy.BUILDER, 16000));
        assertTrue(VillageJobPolicy.shouldPrioritizeWorkOverConversation(VillageJobPolicy.BUILDER, 2000));
        assertTrue(VillageJobPolicy.shouldPrioritizeWorkOverConversation(VillageJobPolicy.BUILDER, 9000));
        assertTrue(VillageJobPolicy.shouldRunFrequentWorkerTick(VillageJobPolicy.MINER));
        assertTrue(VillageJobPolicy.shouldRunFrequentWorkerTick(VillageJobPolicy.FORESTER));
        assertFalse(VillageJobPolicy.shouldRunFrequentWorkerTick(VillageJobPolicy.BUILDER));
        assertTrue(VillageJobPolicy.shouldRunFrequentWorkerTick(VillageJobPolicy.HUNTER));
        assertTrue(VillageJobPolicy.shouldRunFrequentWorkerTick(VillageJobPolicy.SHEPHERD));
        assertTrue(VillageJobPolicy.shouldPrioritizeWorkOverConversation(VillageJobPolicy.HUNTER, 2000));
        assertTrue(VillageJobPolicy.shouldPrioritizeWorkOverConversation(VillageJobPolicy.SHEPHERD, 2000));
        assertFalse(VillageJobPolicy.shouldPrioritizeWorkOverConversation("farmer", 2000));
    }

    @Test
    void workersReturnCargoWhenFullOrWhenTheirShiftEnds() {
        assertFalse(VillageJobPolicy.shouldDeliver(1, 10, true));
        assertTrue(VillageJobPolicy.shouldDeliver(7, 10, true));
        assertTrue(VillageJobPolicy.shouldDeliver(2, 64, true));
        assertTrue(VillageJobPolicy.shouldDeliver(1, 1, false));
    }

    @Test
    void minerNeedsARealSafeShallowRouteThroughSoilIntoStone() {
        assertFalse(VillageJobPolicy.isValidMinePlan(3, 5, 3, 0));
        assertFalse(VillageJobPolicy.isValidMinePlan(4, 1, 3, 0));
        assertFalse(VillageJobPolicy.isValidMinePlan(5, 3, 0, 0));
        assertFalse(VillageJobPolicy.isValidMinePlan(6, 3, 2, 2));
        assertFalse(VillageJobPolicy.isValidMinePlan(11, 3, 2, 0));
        assertTrue(VillageJobPolicy.isValidMinePlan(5, 3, 1, 1));
        assertTrue(VillageJobPolicy.isValidMinePlan(10, 5, 4, 0));
    }

    @Test
    void minesAreKeptAwayFromHomesAndUseBoundedIlluminatedTrips() {
        assertFalse(VillageJobPolicy.isMineSiteFarEnough(43 * 43));
        assertTrue(VillageJobPolicy.isMineSiteFarEnough(44 * 44));
        assertTrue(VillageJobPolicy.shouldPlaceMineTorch(2, 12));
        assertTrue(VillageJobPolicy.shouldPlaceMineTorch(4, 12));
        assertTrue(VillageJobPolicy.shouldPlaceMineTorch(6, 12));
        assertTrue(VillageJobPolicy.shouldPlaceMineTorch(11, 12));
        assertFalse(VillageJobPolicy.shouldPlaceMineTorch(1, 12));
        assertFalse(VillageJobPolicy.shouldPlaceMineTorch(3, 12));
        assertFalse(VillageJobPolicy.shouldPlaceMineTorch(0, 12));
        assertEquals(2, VillageJobPolicy.MINER_TORCH_INTERVAL);
        assertEquals(64, VillageJobPolicy.MINER_TORCH_STARTER_SUPPLY);
        assertFalse(VillageJobPolicy.shouldEndMineTrip(63));
        assertTrue(VillageJobPolicy.shouldEndMineTrip(64));
        assertEquals(91, VillageJobPolicy.MINER_MAX_ROUTE_CELLS);
        assertEquals(80, VillageJobPolicy.MINER_MAX_GALLERY_STEPS);
        assertEquals(64, VillageJobPolicy.MINER_MAX_BLOCKS_PER_TRIP);
        assertEquals(3, VillageJobPolicy.MINER_ENTRANCE_WIDTH);
        assertEquals(3, VillageJobPolicy.MINER_ENTRANCE_HEIGHT);
        assertEquals(20L, VillageJobPolicy.FORESTER_CHOP_INTERVAL_TICKS);
        assertEquals(600, VillageJobPolicy.FORESTER_PLANT_INTERVAL_TICKS);
        assertEquals(20, VillageJobPolicy.MINER_MINE_COOLDOWN_TICKS);
        assertEquals(200, VillageJobPolicy.MINER_SITE_RETRY_INTERVAL_TICKS);
        assertTrue(VillageJobPolicy.isMineSiteSeparated(36L * 36L));
        assertFalse(VillageJobPolicy.isMineSiteSeparated(35L * 35L));
    }

    @Test
    void foresterPlantsOnlyWhereTreesCanLaterBeHarvested() {
        assertFalse(VillageJobPolicy.isForesterPlantingArea(7L * 7L));
        assertTrue(VillageJobPolicy.isForesterPlantingArea(8L * 8L));
        assertTrue(VillageJobPolicy.isForesterPlantingArea(40L * 40L));
        assertFalse(VillageJobPolicy.isForesterPlantingArea(41L * 41L));

        assertFalse(VillageJobPolicy.isForesterTreeInWorkArea(7L * 7L));
        assertTrue(VillageJobPolicy.isForesterTreeInWorkArea(8L * 8L));
        assertTrue(VillageJobPolicy.isForesterTreeInWorkArea(48L * 48L));
        assertFalse(VillageJobPolicy.isForesterTreeInWorkArea(49L * 49L));
    }

    @Test
    void foresterOnlyFellsBoundedWholeTrees() {
        assertFalse(VillageJobPolicy.isHarvestableTree(0));
        assertFalse(VillageJobPolicy.isHarvestableTree(1));
        assertTrue(VillageJobPolicy.isHarvestableTree(2));
        assertTrue(VillageJobPolicy.isHarvestableTree(48));
        assertFalse(VillageJobPolicy.isHarvestableTree(49));
    }
}

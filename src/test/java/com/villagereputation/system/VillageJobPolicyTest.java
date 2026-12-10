package com.villagereputation.system;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class VillageJobPolicyTest {
    @Test
    void roleListContainsOnlyTheThreePlannedWorkerTypes() {
        assertEquals(java.util.List.of("miner", "forester", "builder"), VillageJobPolicy.roles());
        assertTrue(VillageJobPolicy.isValidRole(VillageJobPolicy.MINER));
        assertTrue(VillageJobPolicy.isValidRole(VillageJobPolicy.FORESTER));
        assertTrue(VillageJobPolicy.isValidRole(VillageJobPolicy.BUILDER));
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
    }

    @Test
    void workHoursRespectTheMeetingAndLeisurePeriods() {
        assertFalse(VillageJobPolicy.isWorkTime(1999));
        assertTrue(VillageJobPolicy.isWorkTime(2000));
        assertTrue(VillageJobPolicy.isWorkTime(8999));
        assertFalse(VillageJobPolicy.isWorkTime(9000));
        assertFalse(VillageJobPolicy.isWorkTime(10999));
        assertTrue(VillageJobPolicy.isWorkTime(11000));
        assertTrue(VillageJobPolicy.isWorkTime(11999));
        assertFalse(VillageJobPolicy.isWorkTime(12000));
        assertTrue(VillageJobPolicy.isWorkTime(26000));
    }

    @Test
    void minersAndForestersCannotBePulledIntoConversationDuringWork() {
        assertTrue(VillageJobPolicy.shouldPrioritizeWorkOverConversation(VillageJobPolicy.MINER, 2000));
        assertTrue(VillageJobPolicy.shouldPrioritizeWorkOverConversation(VillageJobPolicy.FORESTER, 11000));
        assertFalse(VillageJobPolicy.shouldPrioritizeWorkOverConversation(VillageJobPolicy.MINER, 9000));
        assertFalse(VillageJobPolicy.shouldPrioritizeWorkOverConversation(VillageJobPolicy.FORESTER, 12000));
        assertFalse(VillageJobPolicy.shouldPrioritizeWorkOverConversation(VillageJobPolicy.BUILDER, 2000));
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
        assertFalse(VillageJobPolicy.isValidMinePlan(8, 3, 2, 0));
        assertTrue(VillageJobPolicy.isValidMinePlan(5, 3, 1, 1));
        assertTrue(VillageJobPolicy.isValidMinePlan(7, 5, 4, 0));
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

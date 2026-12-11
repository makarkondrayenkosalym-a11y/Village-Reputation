package com.villagereputation.system;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class VillagerSchedulePolicyTest {
    @Test
    void adultRoutineUsesMinecraftDayTimeBoundaries() {
        assertEquals(VillagerSchedulePolicy.Activity.SLEEP, VillagerSchedulePolicy.at(0, false, "minecraft:farmer", 50, false).activity());
        assertEquals(VillagerSchedulePolicy.Activity.MORNING, VillagerSchedulePolicy.at(1000, false, "minecraft:farmer", 50, false).activity());
        assertEquals(VillagerSchedulePolicy.Activity.WORK, VillagerSchedulePolicy.at(2000, false, "minecraft:farmer", 50, false).activity());
        assertEquals(VillagerSchedulePolicy.Activity.MEETING, VillagerSchedulePolicy.at(9000, false, "minecraft:farmer", 50, false).activity());
        assertEquals(VillagerSchedulePolicy.Activity.MEETING, VillagerSchedulePolicy.at(10000, false, "minecraft:farmer", 50, false).activity());
        assertEquals(VillagerSchedulePolicy.Activity.WORK, VillagerSchedulePolicy.at(11000, false, "minecraft:farmer", 50, false).activity());
        assertEquals(VillagerSchedulePolicy.Activity.WORK, VillagerSchedulePolicy.at(12000, false, "minecraft:farmer", 50, false).activity());
        assertEquals(VillagerSchedulePolicy.Activity.LEISURE, VillagerSchedulePolicy.at(14000, false, "minecraft:farmer", 50, false).activity());
        assertEquals(VillagerSchedulePolicy.Activity.HOME, VillagerSchedulePolicy.at(18000, false, "minecraft:farmer", 50, true).activity());
        assertEquals(VillagerSchedulePolicy.Activity.SLEEP, VillagerSchedulePolicy.at(22000, false, "minecraft:farmer", 50, false).activity());
    }

    @Test
    void everyRoutineBoundaryIsInclusiveOnTheCorrectSide() {
        assertEquals(VillagerSchedulePolicy.Activity.SLEEP, VillagerSchedulePolicy.at(999, false, "minecraft:farmer", 50, false).activity());
        assertEquals(VillagerSchedulePolicy.Activity.MORNING, VillagerSchedulePolicy.at(1999, false, "minecraft:farmer", 50, false).activity());
        assertEquals(VillagerSchedulePolicy.Activity.WORK, VillagerSchedulePolicy.at(8999, false, "minecraft:farmer", 50, false).activity());
        assertEquals(VillagerSchedulePolicy.Activity.MEETING, VillagerSchedulePolicy.at(9999, false, "minecraft:farmer", 50, false).activity());
        assertEquals(VillagerSchedulePolicy.Activity.MEETING, VillagerSchedulePolicy.at(10999, false, "minecraft:farmer", 50, false).activity());
        assertEquals(VillagerSchedulePolicy.Activity.WORK, VillagerSchedulePolicy.at(11999, false, "minecraft:farmer", 50, false).activity());
        assertEquals(VillagerSchedulePolicy.Activity.WORK, VillagerSchedulePolicy.at(13999, false, "minecraft:farmer", 50, false).activity());
        assertEquals(VillagerSchedulePolicy.Activity.LEISURE, VillagerSchedulePolicy.at(17999, false, "minecraft:farmer", 50, false).activity());
        assertEquals(VillagerSchedulePolicy.Activity.HOME, VillagerSchedulePolicy.at(21999, false, "minecraft:farmer", 50, true).activity());
    }

    @Test
    void dayTimeWrapsAcrossDaysAndNegativeValues() {
        assertEquals(VillagerSchedulePolicy.Activity.SLEEP, VillagerSchedulePolicy.at(48000, false, "minecraft:none", 50, false).activity());
        assertEquals(VillagerSchedulePolicy.Activity.WORK, VillagerSchedulePolicy.at(26000, false, "minecraft:farmer", 50, false).activity());
        assertEquals(VillagerSchedulePolicy.Activity.SLEEP, VillagerSchedulePolicy.at(-1, false, "minecraft:none", 50, false).activity());
    }

    @Test
    void customWorkersKeepMiningForestryAndBuildingSchedulesThroughMeetings() {
        for (long time : new long[]{2000L, 8999L, 9000L, 11000L, 14000L, 15999L}) {
            assertEquals(VillagerSchedulePolicy.Activity.WORK,
                    VillagerSchedulePolicy.at(time, false, "village_reputation:miner", 50, true).activity());
            assertEquals(VillagerSchedulePolicy.Activity.WORK,
                    VillagerSchedulePolicy.at(time, false, "village_reputation:forester", 50, true).activity());
            assertEquals(VillagerSchedulePolicy.Activity.WORK,
                    VillagerSchedulePolicy.at(time, false, "village_reputation:builder", 50, true).activity());
        }
        assertEquals(VillagerSchedulePolicy.Activity.LEISURE,
                VillagerSchedulePolicy.at(16000L, false, "village_reputation:miner", 50, false).activity());
    }

    @Test
    void professionChangesWorkDescription() {
        assertEquals("farm", VillagerSchedulePolicy.at(3000, false, "minecraft:farmer", 50, false).task());
        assertEquals("fish", VillagerSchedulePolicy.at(3000, false, "minecraft:fisherman", 50, false).task());
        assertEquals("study", VillagerSchedulePolicy.at(3000, false, "minecraft:librarian", 50, false).task());
        assertEquals("wander", VillagerSchedulePolicy.at(3000, false, "minecraft:none", 50, false).task());
        assertEquals(VillagerSchedulePolicy.Activity.LEISURE,
                VillagerSchedulePolicy.at(3000, false, "minecraft:nitwit", 50, false).activity());
    }

    @Test
    void familyStatusAndSociabilityChangeRoutineTasksAtExpectedThresholds() {
        assertEquals("family", VillagerSchedulePolicy.at(1500, false, "minecraft:farmer", 50, true).task());
        assertEquals("prepare", VillagerSchedulePolicy.at(1500, false, "minecraft:farmer", 50, false).task());
        assertEquals("family", VillagerSchedulePolicy.at(19000, false, "minecraft:farmer", 50, true).task());
        assertEquals("home", VillagerSchedulePolicy.at(19000, false, "minecraft:farmer", 50, false).task());
        assertEquals("relax", VillagerSchedulePolicy.at(15000, false, "minecraft:farmer", 64, false).task());
        assertEquals("social", VillagerSchedulePolicy.at(15000, false, "minecraft:farmer", 65, false).task());
    }

    @Test
    void babiesHavePlayAndSleepPeriods() {
        assertEquals(VillagerSchedulePolicy.Activity.SLEEP, VillagerSchedulePolicy.at(23000, true, "minecraft:none", 50, true).activity());
        assertEquals(VillagerSchedulePolicy.Activity.CHILD_PLAY, VillagerSchedulePolicy.at(12000, true, "minecraft:none", 50, true).activity());
    }

    @Test
    void socialAndFamilyWindowsDoNotInterruptWorkerShifts() {
        assertFalse(VillagerSchedulePolicy.allowsSocializing(8999));
        assertTrue(VillagerSchedulePolicy.allowsSocializing(9000));
        assertTrue(VillagerSchedulePolicy.allowsSocializing(9999));
        assertTrue(VillagerSchedulePolicy.allowsSocializing(10000));
        assertTrue(VillagerSchedulePolicy.allowsSocializing(10999));
        assertFalse(VillagerSchedulePolicy.allowsSocializing(11000));
        assertFalse(VillagerSchedulePolicy.allowsSocializing(13999));
        assertTrue(VillagerSchedulePolicy.allowsSocializing(14000));
        assertTrue(VillagerSchedulePolicy.allowsSocializing(17999));
        assertFalse(VillagerSchedulePolicy.allowsSocializing(18000));

        assertFalse(VillagerSchedulePolicy.allowsFamilyInteraction(8999));
        assertTrue(VillagerSchedulePolicy.allowsFamilyInteraction(10000));
        assertTrue(VillagerSchedulePolicy.allowsFamilyInteraction(10999));
        assertFalse(VillagerSchedulePolicy.allowsFamilyInteraction(11000));
        assertFalse(VillagerSchedulePolicy.allowsFamilyInteraction(13999));
        assertTrue(VillagerSchedulePolicy.allowsFamilyInteraction(14000));
        assertTrue(VillagerSchedulePolicy.allowsFamilyInteraction(18000));
        assertTrue(VillagerSchedulePolicy.allowsFamilyInteraction(21999));
        assertFalse(VillagerSchedulePolicy.allowsFamilyInteraction(22000));
    }

    @Test
    void highlySociableResidentsReceiveSocialLeisureTask() {
        assertEquals("social", VillagerSchedulePolicy.at(15000, false, "minecraft:farmer", 80, false).task());
        assertEquals("relax", VillagerSchedulePolicy.at(15000, false, "minecraft:farmer", 20, false).task());
    }
}

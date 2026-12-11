package com.villagereputation.achievements;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.assertEquals;

class VillageAchievementPolicyTest {
    @Test
    void reputationMilestonesUseExactBoundaries() {
        assertEquals(List.of(), VillageAchievementPolicy.reputationMilestones(50));
        assertEquals(List.of("first_friend"), VillageAchievementPolicy.reputationMilestones(60));
        assertEquals(List.of("first_friend", "trusted_resident"), VillageAchievementPolicy.reputationMilestones(80));
        assertEquals(List.of("first_friend", "trusted_resident", "village_hero"), VillageAchievementPolicy.reputationMilestones(100));
        assertEquals(List.of("outcast"), VillageAchievementPolicy.reputationMilestones(0));
        assertEquals(List.of("outcast"), VillageAchievementPolicy.reputationMilestones(-20));
    }

    @Test
    void questMilestonesCountOnlyReachedTargets() {
        assertEquals(List.of(), VillageAchievementPolicy.questMilestones(0));
        assertEquals(List.of("first_order"), VillageAchievementPolicy.questMilestones(1));
        assertEquals(List.of("first_order", "three_orders"), VillageAchievementPolicy.questMilestones(3));
        assertEquals(List.of("first_order", "three_orders", "ten_orders"), VillageAchievementPolicy.questMilestones(10));
        assertEquals(List.of("first_order", "three_orders", "ten_orders", "fifty_orders"), VillageAchievementPolicy.questMilestones(50));
    }

    @Test
    void murderMilestonesAreHiddenAndProgressive() {
        assertEquals(List.of(), VillageAchievementPolicy.murderMilestones(0));
        assertEquals(List.of("murderer_hidden"), VillageAchievementPolicy.murderMilestones(1));
        assertEquals(List.of("murderer_hidden", "serial_killer_hidden"), VillageAchievementPolicy.murderMilestones(5));
    }

    @Test
    void heroMilestonesCountDistinctVillageIdsProvidedByCaller() {
        assertEquals(List.of(), VillageAchievementPolicy.heroVillageMilestones(2));
        assertEquals(List.of("hero_of_three_villages"), VillageAchievementPolicy.heroVillageMilestones(3));
        assertEquals(List.of("hero_of_three_villages", "legend_of_five_villages"), VillageAchievementPolicy.heroVillageMilestones(5));
    }
}

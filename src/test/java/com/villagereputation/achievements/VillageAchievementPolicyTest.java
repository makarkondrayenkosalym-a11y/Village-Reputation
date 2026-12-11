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
    void questMilestonesIncludeAllProgressSteps() {
        assertEquals(List.of(), VillageAchievementPolicy.questMilestones(0));
        assertEquals(List.of("first_order"), VillageAchievementPolicy.questMilestones(1));
        assertEquals(List.of("first_order", "three_orders"), VillageAchievementPolicy.questMilestones(3));
        assertEquals(List.of("first_order", "three_orders", "five_orders"), VillageAchievementPolicy.questMilestones(5));
        assertEquals(List.of("first_order", "three_orders", "five_orders", "ten_orders"), VillageAchievementPolicy.questMilestones(10));
        assertEquals(List.of("first_order", "three_orders", "five_orders", "ten_orders", "twenty_five_orders"), VillageAchievementPolicy.questMilestones(25));
        assertEquals(List.of("first_order", "three_orders", "five_orders", "ten_orders", "twenty_five_orders", "fifty_orders"), VillageAchievementPolicy.questMilestones(50));
    }

    @Test
    void animalAndResidentRequestsAwardTheirOwnMilestones() {
        assertEquals(List.of("cat_rescuer"), VillageAchievementPolicy.eventMilestones("cat", 1));
        assertEquals(List.of("cat_rescuer", "cat_collector"), VillageAchievementPolicy.eventMilestones("cat", 5));
        assertEquals(List.of("dog_friend"), VillageAchievementPolicy.eventMilestones("dog", 1));
        assertEquals(List.of("missing_neighbor"), VillageAchievementPolicy.eventMilestones("lost_villager", 1));
    }

    @Test
    void villageCrisesAndWorkHaveTheirOwnMilestones() {
        assertEquals(List.of("firefighter"), VillageAchievementPolicy.eventMilestones("fire", 1));
        assertEquals(List.of("firefighter", "firefighter_veteran"), VillageAchievementPolicy.eventMilestones("fire", 3));
        assertEquals(List.of("golem_doctor"), VillageAchievementPolicy.eventMilestones("golem", 1));
        assertEquals(List.of("green_thumb"), VillageAchievementPolicy.eventMilestones("farm", 1));
        assertEquals(List.of("bread_basket"), VillageAchievementPolicy.eventMilestones("food", 1));
        assertEquals(List.of("village_defender"), VillageAchievementPolicy.eventMilestones("raid", 1));
        assertEquals(List.of("village_defender", "village_defender_veteran"), VillageAchievementPolicy.eventMilestones("raid", 3));
        assertEquals(List.of("caravan_friend"), VillageAchievementPolicy.eventMilestones("caravan", 1));
        assertEquals(List.of("trader_returned"), VillageAchievementPolicy.eventMilestones("missing_trader", 1));
        assertEquals(List.of("traveler_guide"), VillageAchievementPolicy.eventMilestones("traveler", 1));
        assertEquals(List.of(), VillageAchievementPolicy.eventMilestones("unknown", 1));
    }

    @Test
    void multipleVillageAndEventVarietyMilestonesUseExactThresholds() {
        assertEquals(List.of(), VillageAchievementPolicy.helperVillageMilestones(2));
        assertEquals(List.of("helper_three_villages"), VillageAchievementPolicy.helperVillageMilestones(3));
        assertEquals(List.of("helper_three_villages", "helper_ten_villages"), VillageAchievementPolicy.helperVillageMilestones(10));
        assertEquals(List.of(), VillageAchievementPolicy.eventVarietyMilestones(4));
        assertEquals(List.of("event_variety_five"), VillageAchievementPolicy.eventVarietyMilestones(5));
        assertEquals(List.of("event_variety_five", "event_variety_all"), VillageAchievementPolicy.eventVarietyMilestones(10));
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

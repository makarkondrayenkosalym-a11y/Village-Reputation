package com.villagereputation.system;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class VillageRepairPolicyTest {
    @Test
    void skipsUnloadedEntriesAndSelectsFirstLoadedRepairInQueueOrder() {
        List<String> queue = List.of("unloaded-a", "loaded-b", "loaded-c");
        Set<String> loaded = Set.of("loaded-b", "loaded-c");
        assertEquals("loaded-b", VillageRepairPolicy.firstLoaded(queue, loaded::contains));
    }

    @Test
    void returnsNullWhenNoRepairChunkIsLoaded() {
        assertNull(VillageRepairPolicy.firstLoaded(List.of("a", "b"), ignored -> false));
    }

    @Test
    void handlesMissingQueueOrPredicateSafely() {
        assertNull(VillageRepairPolicy.firstLoaded(null, ignored -> true));
        assertNull(VillageRepairPolicy.firstLoaded(List.of("a"), null));
    }
}

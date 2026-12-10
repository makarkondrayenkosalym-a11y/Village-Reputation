package com.villagereputation.system;

import java.util.function.Predicate;

/** Small, deterministic selection rule for chunk-safe repair queues. */
public final class VillageRepairPolicy {
    public static <T> T firstLoaded(Iterable<T> entries, Predicate<T> isLoaded) {
        if (entries == null || isLoaded == null) return null;
        for (T entry : entries) {
            if (entry != null && isLoaded.test(entry)) return entry;
        }
        return null;
    }

    private VillageRepairPolicy() {}
}

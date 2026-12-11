package com.villagereputation.system;

/** Small, deterministic rules for displaying the village news chronicle. */
public final class VillageChroniclePolicy {
    public static final int PAGE_SIZE = 4;
    public static final int MAX_ENTRIES = 12;

    public static int pageCount(int entryCount) {
        if (entryCount <= 0) return 0;
        return (Math.min(entryCount, MAX_ENTRIES) + PAGE_SIZE - 1) / PAGE_SIZE;
    }

    public static boolean isValidPage(int page, int entryCount) {
        return page >= 0 && page < pageCount(entryCount);
    }

    public static int startIndex(int page) {
        return Math.max(0, page) * PAGE_SIZE;
    }

    public static int endExclusive(int page, int entryCount) {
        if (!isValidPage(page, entryCount)) return startIndex(page);
        return Math.min(Math.min(entryCount, MAX_ENTRIES), startIndex(page) + PAGE_SIZE);
    }

    private VillageChroniclePolicy() {}
}

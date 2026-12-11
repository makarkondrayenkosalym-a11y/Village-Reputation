package com.villagereputation.system;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class VillageChroniclePolicyTest {
    @Test
    void chronicleUsesFourEntriesPerPageAndThreePagesAtMost() {
        assertEquals(0, VillageChroniclePolicy.pageCount(0));
        assertEquals(1, VillageChroniclePolicy.pageCount(1));
        assertEquals(1, VillageChroniclePolicy.pageCount(4));
        assertEquals(2, VillageChroniclePolicy.pageCount(5));
        assertEquals(3, VillageChroniclePolicy.pageCount(12));
        assertEquals(3, VillageChroniclePolicy.pageCount(50));
    }

    @Test
    void pageRangesDoNotOverlapAndCoverEverySavedEntry() {
        assertTrue(VillageChroniclePolicy.isValidPage(0, 5));
        assertTrue(VillageChroniclePolicy.isValidPage(1, 5));
        assertFalse(VillageChroniclePolicy.isValidPage(2, 5));
        assertEquals(0, VillageChroniclePolicy.startIndex(0));
        assertEquals(4, VillageChroniclePolicy.endExclusive(0, 5));
        assertEquals(4, VillageChroniclePolicy.startIndex(1));
        assertEquals(5, VillageChroniclePolicy.endExclusive(1, 5));
    }

    @Test
    void commonVillageEventsReceiveUsefulDetailText() {
        assertTrue(VillageChroniclePolicy.defaultDetails("К деревне прибыл караван")
                .contains("торговцы"));
        assertTrue(VillageChroniclePolicy.defaultDetails("В деревне начался небольшой пожар")
                .contains("потушить огонь"));
        assertTrue(VillageChroniclePolicy.defaultDetails("Житель получил подарок")
                .contains("отношения"));
        assertTrue(VillageChroniclePolicy.defaultDetails("Жители выдали контракт «Строительство»")
                .contains("выполнить"));
    }
}

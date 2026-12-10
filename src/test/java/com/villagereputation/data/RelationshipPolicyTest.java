package com.villagereputation.data;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RelationshipPolicyTest {
    @Test
    void valuesAreClampedAcrossNegativeAndPositiveBounds() {
        assertEquals(-100, RelationshipPolicy.clamp(-500));
        assertEquals(-60, RelationshipPolicy.clamp(-60));
        assertEquals(0, RelationshipPolicy.clamp(0));
        assertEquals(75, RelationshipPolicy.clamp(75));
        assertEquals(100, RelationshipPolicy.clamp(500));
    }

    @Test
    void signedRelationshipChangesCannotOverflow() {
        assertEquals(100, RelationshipPolicy.applyChange(0, Integer.MAX_VALUE));
        assertEquals(-100, RelationshipPolicy.applyChange(0, Integer.MIN_VALUE));
        assertEquals(-95, RelationshipPolicy.applyChange(-100, 5));
        assertEquals(95, RelationshipPolicy.applyChange(100, -5));
    }

    @Test
    void unknownRelationshipsRemainNeutralInsteadOfBeingTreatedAsHostility() {
        assertEquals(0, RelationshipPolicy.clamp(0));
        assertFalse(RelationshipPolicy.shouldAvoid(0));
    }

    @Test
    void hostileAndFriendlyThresholdsAreDistinct() {
        assertTrue(RelationshipPolicy.shouldAvoid(-35));
        assertTrue(RelationshipPolicy.shouldAvoid(-80));
        assertFalse(RelationshipPolicy.shouldAvoid(-34));
        assertTrue(RelationshipPolicy.shouldApproach(35));
        assertTrue(RelationshipPolicy.shouldApproach(90));
        assertFalse(RelationshipPolicy.shouldApproach(34));
    }
}

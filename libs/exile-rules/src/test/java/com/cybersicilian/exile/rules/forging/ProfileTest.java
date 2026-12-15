package com.cybersicilian.exile.rules.forging;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ProfileTest {
    @Test
    void idsRoundTrip() {
        for (Profile p : Profile.values()) {
            assertEquals(Optional.of(p), Profile.byId(p.id()));
        }
        assertEquals(Optional.empty(), Profile.byId("wavy"));
        assertEquals(0, Profile.STRAIGHT.ordinal(), "a saved profile keeps its meaning: straight comes first");
    }

    @Test
    void theBasicProfilesOpenAtSmithingOne() {
        for (Profile p : Profile.values()) {
            assertEquals(Profile.BASIC_LEVEL, p.level());
            assertTrue(p.open(Profile.BASIC_LEVEL));
        }
        assertTrue(Profile.STRAIGHT.open(0), "the straight part needs no skill");
        assertFalse(Profile.CURVED.open(0));
    }

    @Test
    void theToolLeansByItsFirstShapedPart() {
        assertFalse(Profile.STRAIGHT.leans());
        assertTrue(Profile.LEAF.leans());
        assertEquals(Optional.empty(), Profile.lean(List.of(Profile.STRAIGHT, Profile.STRAIGHT)));
        assertEquals(Optional.of(Profile.BROAD), Profile.lean(List.of(Profile.STRAIGHT, Profile.BROAD, Profile.CURVED)));
        assertEquals(Optional.of(Profile.CURVED), Profile.lean(Arrays.asList(null, Profile.CURVED)), "an empty slot is skipped");
    }
}

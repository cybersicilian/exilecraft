package com.cybersicilian.exile.rules.chemistry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.chemistry.Corrosion.Kind;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Corrosion from makeup (#982). */
class CorrosionTest {
    @Test
    void ironRustsAndItsAlloysFollowTheirMakeup() {
        assertEquals(Kind.RUSTS, Corrosion.of(List.of("Fe")));
        assertEquals(Kind.RUSTS, Corrosion.of(List.of("Fe", "C")), "steel is still mostly iron");
        assertEquals(Kind.RESISTS, Corrosion.of(List.of("Fe", "Cr", "C")), "chromium makes it stainless");
        assertEquals(Kind.RESISTS, Corrosion.of(List.of("Fe", "Ni")));
    }

    @Test
    void copperPatinasAndBronzeResists() {
        assertEquals(Kind.PATINAS, Corrosion.of(List.of("Cu")));
        assertEquals(Kind.RESISTS, Corrosion.of(List.of("Cu", "Sn")), "bronze");
        assertEquals(Kind.RESISTS, Corrosion.of(List.of("Cu", "Zn")), "brass");
        assertEquals(Kind.INERT, Corrosion.of(List.of("Sn")), "tin is a plating, C16");
    }

    @Test
    void otherMakeupsAreInert() {
        assertEquals(Kind.INERT, Corrosion.of(List.of("Au")));
        assertEquals(Kind.INERT, Corrosion.of(List.of("C", "H", "O")));
        assertEquals(Kind.INERT, Corrosion.of(List.of()));
        assertEquals(Kind.INERT, Corrosion.of(null));
    }

    @Test
    void aPieceRustsWhenMostOfItsMetalDoes() {
        assertEquals(Kind.RUSTS, Corrosion.ofParts(List.of(Kind.RUSTS, Kind.INERT, Kind.INERT)), "an iron head on wood");
        assertEquals(Kind.RUSTS, Corrosion.ofParts(List.of(Kind.RUSTS, Kind.RUSTS, Kind.RESISTS)));
        assertEquals(Kind.RESISTS, Corrosion.ofParts(List.of(Kind.RUSTS, Kind.RESISTS)), "half is not most");
        assertEquals(Kind.PATINAS, Corrosion.ofParts(List.of(Kind.PATINAS, Kind.INERT)));
        assertEquals(Kind.INERT, Corrosion.ofParts(List.of(Kind.INERT, Kind.INERT)));
    }

    @Test
    void rustDoublesWearOnlyWetAndUnoiled() {
        assertEquals(2, Corrosion.wear(Kind.RUSTS, true, false, 1));
        assertEquals(1, Corrosion.wear(Kind.RUSTS, false, false, 1), "dry iron wears as it always did");
        assertEquals(1, Corrosion.wear(Kind.RUSTS, true, true, 1), "oil keeps the wet off");
        assertEquals(3, Corrosion.wear(Kind.RESISTS, true, false, 3));
        assertEquals(3, Corrosion.wear(Kind.PATINAS, true, false, 3), "a patina costs nothing");
        assertEquals(0, Corrosion.wear(Kind.RUSTS, true, false, 0));
    }

    @Test
    void anOilingLastsADay() {
        long now = 1000;
        assertTrue(Corrosion.oiled(now + Corrosion.OIL_TICKS, now + Corrosion.OIL_TICKS - 1));
        assertFalse(Corrosion.oiled(now + Corrosion.OIL_TICKS, now + Corrosion.OIL_TICKS));
        assertFalse(Corrosion.oiled(0, now), "never oiled");
    }
}

package com.cybersicilian.exile.rules.survey;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.survey.Readings.Instrument;
import com.cybersicilian.exile.rules.survey.Readings.Sight;
import java.util.EnumSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ReadingsTest {
    static final Set<Instrument> ALL = EnumSet.allOf(Instrument.class);
    static final Sight NOON = new Sight(true, true, true, true, true);
    static final Sight NIGHT = new Sight(true, true, true, false, true);
    static final Sight CAVE = new Sight(true, true, false, true, true);

    @Test
    void nothingReadsThatIsNotCarried() {
        for (Instrument i : Instrument.values()) assertFalse(Readings.reads(i, Set.of(), NOON), i.id());
    }

    @Test
    void theSextantNeedsTheSunAndTheStarChartGivesItTheNight() {
        Set<Instrument> sextant = EnumSet.of(Instrument.SEXTANT);
        assertEquals(0, Readings.decimals(Instrument.SEXTANT, sextant, NOON));
        assertEquals(Readings.NO_FIX, Readings.decimals(Instrument.SEXTANT, sextant, NIGHT));
        assertEquals(Readings.NO_FIX, Readings.decimals(Instrument.SEXTANT, sextant, CAVE));
        assertEquals(0, Readings.decimals(Instrument.SEXTANT, ALL, NIGHT));
        assertEquals(2, Readings.decimals(Instrument.THEODOLITE, ALL, NOON));
        assertEquals(Readings.NO_FIX, Readings.decimals(Instrument.SEXTANT, ALL, new Sight(true, true, true, true, false)));
    }

    @Test
    void theGpsFixesUndergroundButNotOffTheGlobe() {
        assertEquals(2, Readings.decimals(Instrument.GPS, EnumSet.of(Instrument.GPS), CAVE));
        assertEquals(Readings.NO_FIX, Readings.decimals(Instrument.GPS, ALL, new Sight(false, false, true, true, true)));
    }

    @Test
    void headingsRoundToAPointOrADegree() {
        assertEquals("N", Readings.heading(359, false));
        assertEquals("SW", Readings.heading(225, false));
        assertEquals("218\u00b0", Readings.heading(218.4, true));
        assertEquals("0\u00b0", Readings.heading(359.8, true));
        assertEquals("NW", Readings.heading(-45, false));
    }

    @Test
    void deadReckoningKeepsTheLastFixForAMinuteOnly() {
        assertTrue(Readings.keepsFix(true, 100, 100 + Readings.KEPT_FIX_TICKS));
        assertFalse(Readings.keepsFix(true, 100, 101 + Readings.KEPT_FIX_TICKS));
        assertFalse(Readings.keepsFix(false, 100, 150), "without the perk a fix goes with the sky");
        assertFalse(Readings.keepsFix(true, 100, 50), "a fix from the future (a new world's clock) is no fix");
    }

    @Test
    void theClockIsNoonAtZero() {
        assertEquals("12:00", Readings.clock(0));
        assertEquals("00:00", Readings.clock(0.5));
        assertEquals("18:00", Readings.clock(0.25));
    }
}

package com.cybersicilian.exile.rules.body;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

/** The {@code area} exposure trigger's place predicate (#1169): bands, the sky and a roof decide the dose. */
class AreaTest {
    private static Area.Here at(int y, int light, double pollution, boolean openSky, boolean storming, int roof) {
        return new Area.Here(y, light, pollution, openSky, storming, roof);
    }

    private static final Area.Here OPEN = at(64, 15, 0, true, false, Area.NO_ROOF);

    @Test
    void anywhereDosesEverySpot() {
        assertTrue(Area.ANYWHERE.doses(OPEN));
        assertTrue(Area.ANYWHERE.doses(at(-60, 0, 1, false, false, 1)), "no shelter: a roof doesn't help");
    }

    @Test
    void theDepthBandIsInclusive() {
        Area deep = new Area(-64, 0, 0, 15, 0, false, 0);
        assertTrue(deep.doses(at(0, 15, 0, true, false, Area.NO_ROOF)));
        assertTrue(deep.doses(at(-64, 15, 0, true, false, Area.NO_ROOF)));
        assertFalse(deep.doses(at(1, 15, 0, true, false, Area.NO_ROOF)), "climb out of the band");
        assertFalse(deep.doses(at(-65, 15, 0, true, false, Area.NO_ROOF)));
    }

    @Test
    void lightingTheCaveAnswersADarkDose() {
        Area dark = new Area(Integer.MIN_VALUE, Integer.MAX_VALUE, 0, 3, 0, false, 0);
        assertTrue(dark.doses(at(10, 3, 0, false, false, 2)));
        assertFalse(dark.doses(at(10, 4, 0, false, false, 2)), "a torch lifts it out");
    }

    @Test
    void smogNeedsThePollutionLine() {
        Area smog = new Area(Integer.MIN_VALUE, Integer.MAX_VALUE, 0, 15, 0.5, false, 0);
        assertFalse(smog.doses(at(64, 15, 0.49, true, false, Area.NO_ROOF)), "scrubbed below the line");
        assertTrue(smog.doses(at(64, 15, 0.5, true, false, Area.NO_ROOF)));
    }

    @Test
    void aStormDosesOnlyUnderTheOpenSky() {
        Area sour = new Area(Integer.MIN_VALUE, Integer.MAX_VALUE, 0, 15, 0, true, 0);
        assertTrue(sour.doses(at(64, 15, 0, true, true, Area.NO_ROOF)));
        assertFalse(sour.doses(at(64, 15, 0, true, false, Area.NO_ROOF)), "clear skies");
        assertFalse(sour.doses(at(64, 15, 0, false, true, 1)), "indoors in a storm");
    }

    @Test
    void aRoofWithinReachStopsTheDose() {
        Area ash = new Area(Integer.MIN_VALUE, Integer.MAX_VALUE, 0, 15, 0, false, 6);
        assertTrue(ash.doses(OPEN));
        assertTrue(ash.sheltered(at(64, 15, 0, false, false, 6)));
        assertFalse(ash.doses(at(64, 15, 0, false, false, 1)), "a roof right overhead");
        assertFalse(ash.doses(at(64, 15, 0, false, false, 6)), "at the edge of reach");
        assertTrue(ash.doses(at(64, 15, 0, false, false, 7)), "a cavern ceiling far overhead is no roof");
    }

    private static Area.Here wet(int depth, int light, boolean underwater) {
        return new Area.Here(63 - depth, light, 0, false, false, Area.NO_ROOF, depth, underwater);
    }

    /** #1170, the Deep: from 24 blocks below the sea, one more band every ten, only with water over the head. */
    private static final Area DEEP = new Area(Integer.MIN_VALUE, Integer.MAX_VALUE, 0, 15, 0, false, 0, 24, 10, true);

    @Test
    void eachTenBlocksDeeperIsOneMoreBand() {
        assertEquals(0, DEEP.bands(wet(23, 0, true)), "above the Deep");
        assertEquals(1, DEEP.bands(wet(24, 0, true)), "the first band is inclusive");
        assertEquals(1, DEEP.bands(wet(33, 0, true)));
        assertEquals(2, DEEP.bands(wet(34, 0, true)));
        assertEquals(10, DEEP.bands(wet(118, 0, true)), "the Abyssal Chasm's floor");
    }

    @Test
    void airAroundTheHeadHoldsOffTheDeep() {
        assertEquals(0, DEEP.bands(wet(60, 0, false)), "a sealed room or a diving bell at depth");
        assertFalse(DEEP.doses(OPEN), "dry land at sea level");
    }

    @Test
    void theDarkBandLiftsWithLight() {
        Area dark = new Area(Integer.MIN_VALUE, Integer.MAX_VALUE, 0, 7, 0, false, 0, 24, 10, true);
        assertEquals(3, dark.bands(wet(44, 7, true)));
        assertEquals(0, dark.bands(wet(44, 8, true)), "a sea lantern brought down");
    }

    @Test
    void aSoundingReadsTheBandByDepthAlone() {
        assertEquals(0, DEEP.bandAt(23), "above the Deep");
        assertEquals(1, DEEP.bandAt(24));
        assertEquals(10, DEEP.bandAt(118), "the Abyssal Chasm's floor");
        assertEquals(DEEP.bands(wet(60, 0, true)), DEEP.bandAt(60), "the band a diver feels there");
        assertEquals(4, DEEP.bandAt(60), "read from a diving bell, where the Deep doesn't reach");
        assertEquals(0, Area.ANYWHERE.bandAt(100), "no depth band");
    }

    @Test
    void oneBandWithoutAStep() {
        assertEquals(1, Area.ANYWHERE.bands(OPEN));
        Area flat = new Area(Integer.MIN_VALUE, Integer.MAX_VALUE, 0, 15, 0, false, 0, 24, 0, true);
        assertEquals(1, flat.bands(wet(100, 0, true)));
    }

    @Test
    void respirationKeepsBreathAsItDoesFromDrowning() {
        assertEquals(6, Area.breathDrain(2, 3, 0));
        assertEquals(3, Area.breathDrain(2, 3, 1), "Respiration I keeps one breath in two");
        assertEquals(2, Area.breathDrain(2, 3, 2));
        assertEquals(0, Area.breathDrain(2, 0, 0), "out of the Deep");
        assertEquals(0, Area.breathDrain(0, 5, 0), "a source that only doses");
    }

    /** #1608, thin air: from y 600, one more band every hundred blocks higher; anything lower is clear. */
    private static final Area THIN_AIR = new Area(600, Integer.MAX_VALUE, 0, 15, 0, false, 0, Integer.MIN_VALUE, 100, false);

    @Test
    void eachHundredBlocksHigherIsOneMoreBandOfThinAir() {
        assertEquals(0, THIN_AIR.bands(at(599, 15, 0, true, false, Area.NO_ROOF)), "below the line");
        assertEquals(1, THIN_AIR.bands(at(600, 15, 0, true, false, Area.NO_ROOF)), "the first band is inclusive");
        assertEquals(1, THIN_AIR.bands(at(699, 15, 0, true, false, Area.NO_ROOF)));
        assertEquals(2, THIN_AIR.bands(at(700, 15, 0, true, false, Area.NO_ROOF)));
        assertEquals(6, THIN_AIR.bands(at(1150, 15, 0, true, false, Area.NO_ROOF)), "the tallest summits");
        assertEquals(4, THIN_AIR.bands(at(900, 15, 0, false, false, 1)), "no roof keeps thin air off");
    }

    @Test
    void aPlainHeightBandStillDosesOnce() {
        Area band = new Area(600, Integer.MAX_VALUE, 0, 15, 0, false, 0);
        assertEquals(1, band.bands(at(1100, 15, 0, true, false, Area.NO_ROOF)), "no band: one dose however high");
    }
}

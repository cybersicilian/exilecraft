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
}

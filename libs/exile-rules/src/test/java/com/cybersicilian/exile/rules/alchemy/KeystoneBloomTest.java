package com.cybersicilian.exile.rules.alchemy;

import static com.cybersicilian.exile.rules.alchemy.KeystoneBloom.Moment.*;
import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.alchemy.KeystoneBloom.Sky;
import org.junit.jupiter.api.Test;

/** #1310: each keystone herb opens only at its moment. */
class KeystoneBloomTest {
    /** A clear, open, mild day at {@code t}, full moon, no lava. */
    private static Sky at(long t) { return new Sky(t, t, 0, 0, false, true, 16, false); }

    @Test
    void sunwortOpensAtNoonInFullSunOnly() {
        assertTrue(KeystoneBloom.blooms(NOON_SUN, at(6_000)));
        assertFalse(KeystoneBloom.blooms(NOON_SUN, at(1_000)), "morning");
        assertFalse(KeystoneBloom.blooms(NOON_SUN, at(24_000 + 500)), "dawn of another day");
        assertTrue(KeystoneBloom.blooms(NOON_SUN, at(24_000 * 5 + 6_000)), "noon of any day");
        assertFalse(KeystoneBloom.blooms(NOON_SUN, new Sky(6_000, 0, 0, 0, true, true, 16, false)), "rain");
        assertFalse(KeystoneBloom.blooms(NOON_SUN, new Sky(6_000, 0, 0, 0, false, false, 16, false)), "shade");
    }

    @Test
    void nightlaceAndGravebellOpenByNightGravebellOnlyAtFullMoon() {
        assertTrue(KeystoneBloom.blooms(NIGHT, at(18_000)));
        assertFalse(KeystoneBloom.blooms(NIGHT, at(6_000)));
        assertTrue(KeystoneBloom.blooms(FULL_MOON, at(18_000)));
        assertFalse(KeystoneBloom.blooms(FULL_MOON, new Sky(18_000, 0, 0, 4, false, true, 16, false)), "new moon");
        assertFalse(KeystoneBloom.blooms(FULL_MOON, at(6_000)), "the full moon is not up by day");
    }

    @Test
    void flickerrootBlinksOnItsOwnRhythm() {
        long b = KeystoneBloom.BLINK_TICKS;
        assertTrue(KeystoneBloom.blooms(BLINK, at(0)));
        assertFalse(KeystoneBloom.blooms(BLINK, at(b)));
        assertTrue(KeystoneBloom.blooms(BLINK, at(2 * b)));
        assertFalse(KeystoneBloom.blooms(BLINK, new Sky(0, 0, b, 0, false, true, 16, false)), "a plant out of step");
    }

    @Test
    void rainleafOpensWhileItRainsEvenUnderCover() {
        assertTrue(KeystoneBloom.blooms(RAIN, new Sky(6_000, 0, 0, 0, true, false, 40, false)));
        assertFalse(KeystoneBloom.blooms(RAIN, at(6_000)));
    }

    @Test
    void frostspineOpensTheMorningAfterAFrost() {
        assertTrue(KeystoneBloom.blooms(FROST_MORNING, new Sky(1_000, 0, 0, 0, false, true, 2, false)));
        assertTrue(KeystoneBloom.blooms(FROST_MORNING, new Sky(23_500, 0, 0, 0, false, true, -10, false)), "dawn");
        assertFalse(KeystoneBloom.blooms(FROST_MORNING, new Sky(1_000, 0, 0, 0, false, true, 16, false)), "no frost");
        assertFalse(KeystoneBloom.blooms(FROST_MORNING, new Sky(6_000, 0, 0, 0, false, true, -10, false)), "noon");
    }

    @Test
    void cinderbloomOpensByDayBesideLava() {
        assertTrue(KeystoneBloom.blooms(DAY_BY_LAVA, new Sky(3_000, 0, 0, 0, false, false, 40, true)));
        assertFalse(KeystoneBloom.blooms(DAY_BY_LAVA, new Sky(3_000, 0, 0, 0, false, false, 40, false)), "no lava");
        assertFalse(KeystoneBloom.blooms(DAY_BY_LAVA, new Sky(15_000, 0, 0, 0, false, false, 40, true)), "night");
        assertTrue(DAY_BY_LAVA.needsLava());
        assertFalse(NOON_SUN.needsLava());
    }

    @Test
    void stormbloomOpensUnderAStormHighUpOnly() {
        assertTrue(KeystoneBloom.blooms(STORM_ALOFT, new Sky(6_000, 0, 0, 0, true, true, 16, false, true, true)));
        assertTrue(KeystoneBloom.blooms(STORM_ALOFT, new Sky(18_000, 0, 0, 0, false, true, -5, false, true, true)),
                "a dry thunderhead over the cloud sea, by night");
        assertFalse(KeystoneBloom.blooms(STORM_ALOFT, new Sky(6_000, 0, 0, 0, true, true, 16, false, false, true)), "rain is not a storm");
        assertFalse(KeystoneBloom.blooms(STORM_ALOFT, new Sky(6_000, 0, 0, 0, true, true, 16, false, true, false)), "too low");
        assertFalse(KeystoneBloom.blooms(STORM_ALOFT, new Sky(6_000, 0, 0, 0, true, false, 16, false, true, true)), "under a roof");
        assertFalse(KeystoneBloom.blooms(STORM_ALOFT, at(6_000)), "the short form is never stormy");
    }
}

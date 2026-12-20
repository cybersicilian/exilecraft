package com.cybersicilian.exile.rules.sky;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.calendar.Reckonings;
import com.cybersicilian.exile.rules.sky.Sky.View;
import org.junit.jupiter.api.Test;

class SkyTest {
    static final SkyCalibration FALL = SkyCalibration.FALL;
    /** A planet's plain sky, for the rules of the turn itself: the pole over the Foundry, no lean. */
    static final SkyCalibration PLAIN = FALL.plain();
    static final double SPRING = FALL.springEquinox();
    static final double EPS = 1e-9;

    /** Vanilla's sky turn: {@code rotY(-90°) rotX(timeOfDay * 360°)}, as LevelRenderer and CelesTech build it. */
    static Rotation vanillaSky(double dayTime) {
        double a = Sky.TAU * Sky.vanillaTimeOfDay(dayTime);
        Rotation y = new Rotation(0, 0, -1, 0, 1, 0, 1, 0, 0);
        Rotation x = new Rotation(1, 0, 0, 0, Math.cos(a), -Math.sin(a), 0, Math.sin(a), Math.cos(a));
        return y.times(x);
    }

    static void assertDir(Dir want, Dir got, double eps) {
        assertEquals(want.x(), got.x(), eps, "x");
        assertEquals(want.y(), got.y(), eps, "y");
        assertEquals(want.z(), got.z(), eps, "z");
    }

    @Test
    void localMidnightDoesNotRequireTheSunToReachTheNadir() {
        for (double latitude : new double[]{-60, 0, 60}) {
            for (double longitude : new double[]{-90, 0, 90, 180}) {
                double t = 18000 - 24000 * longitude / 360;
                for (double season : new double[]{SPRING, SPRING + 20}) {
                    assertEquals(18000, Sky.solarTickOfDay(Sky.at(PLAIN, t, season), latitude, longitude));
                    assertEquals(0, Sky.solarTickOfDay(Sky.at(PLAIN, t + 6000, season), latitude, longitude));
                }
            }
        }
    }

    @Test
    void vanillasCurveIsKeptExactly() {
        assertEquals(0, Sky.vanillaTimeOfDay(6000), EPS);
        assertEquals(0.5, Sky.vanillaTimeOfDay(18000), EPS);
        assertEquals(0.7845, Sky.vanillaTimeOfDay(0), 1e-4);
        assertEquals(Sky.vanillaTimeOfDay(1234), Sky.vanillaTimeOfDay(1234 + 24000 * 7L), EPS);
    }

    @Test
    void vanillasHoursAreReadBackFromItsTimeOfDay() {
        for (long t = 0; t < 24000; t += 250) assertEquals(t, Sky.vanillaTickOfDay(Sky.vanillaTimeOfDay(t)), 1.0, "tick " + t);
        assertEquals(6000, Sky.vanillaTickOfDay(0));
        assertEquals(18000, Sky.vanillaTickOfDay(0.5));
    }

    @Test
    void theCalendarPlacesTheSolsticesAndEquinoxes() {
        var r = Reckonings.FALL;
        assertEquals(146.5, FALL.winterSolstice(), EPS, "Hearthwatch, the 7th of Longnight");
        assertEquals(r.feastDay("hearthwatch", r.yearOfDayZero()), (long) FALL.winterSolstice());
        assertEquals(r.day(r.yearOfDayZero(), r.monthIndex("sowing"), 7), (long) SPRING);
        assertEquals(r.day(r.yearOfDayZero(), r.monthIndex("highsun"), 7), (long) FALL.summerSolstice());
        assertEquals(r.feastDay("harvest_home", r.yearOfDayZero()), (long) (SPRING + r.yearDays() / 2.0),
                "the autumn equinox is Harvest Home");
    }

    @Test
    void onThePrimeMeridiansEquatorAtAnEquinoxTheSunIsVanillas() {
        for (long t = 0; t < 48000; t += 7) {
            View v = Sky.view(FALL, t, SPRING, 0, 0);
            double a = Sky.TAU * Sky.vanillaTimeOfDay(t);
            assertDir(new Dir(-Math.sin(a), Math.cos(a), 0), v.sun(), EPS);
            assertEquals(Sky.vanillaTimeOfDay(t), v.timeOfDay(), 1e-9);
        }
    }

    @Test
    void withoutTiltTheWholeSkyIsVanillas() {
        SkyCalibration flat = FALL.withTilt(0);
        for (long t = 0; t < 24000; t += 113) {
            Rotation want = vanillaSky(t), got = Sky.view(flat, t, 31.7, 0, 0).sky();
            for (Dir axis : new Dir[]{new Dir(1, 0, 0), new Dir(0, 1, 0), new Dir(0, 0, 1)}) {
                assertDir(want.apply(axis), got.apply(axis), 1e-9);
            }
        }
    }

    @Test
    void everyPlaceOnTheEquatorHasVanillasDayAtItsLocalTime() {
        for (double lon : new double[]{-150, -90, 45, 90, 180}) {
            for (long t = 0; t < 24000; t += 250) {
                double local = t + 24000 * lon / 360;
                assertEquals(Sky.vanillaTimeOfDay(local), Sky.view(FALL, t, SPRING, 0, lon).timeOfDay(), 1e-9);
            }
        }
    }

    @Test
    void theSunRisesInTrueEast() {
        // Prime meridian: true east is +x. Due north of the Foundry on the map (180°): true east is -x.
        View prime = Sky.view(FALL, 0, SPRING, 20, 0), far = Sky.view(FALL, 12000, SPRING, 20, 180);
        assertTrue(prime.sun().x() > 0.9, "prime meridian sunrise toward +x: " + prime.sun());
        assertTrue(far.sun().x() < -0.9, "far side sunrise toward -x: " + far.sun());
    }

    @Test
    void aPlainSkysPoleHasNoDailyCycleOnlySeasons() {
        double summer = FALL.summerSolstice(), winter = FALL.winterSolstice();
        for (long t = 0; t < 24000; t += 500) {
            assertEquals(23.44, Sky.view(PLAIN, t, summer, 90, 0).sunAltitude(), 1e-6);
            assertEquals(-23.44, Sky.view(PLAIN, t, winter, 90, 0).sunAltitude(), 1e-6);
            assertEquals(0, Sky.view(PLAIN, t, SPRING, 90, 0).sunAltitude(), 1e-6);
        }
    }

    /** Ticks of vanilla's clear-weather day in one day at a place. */
    static int dayTicks(double lat, double lon, double doy) {
        int n = 0;
        for (long t = 0; t < 24000; t += 40) {
            var m = Sky.at(FALL, t, doy);
            if (Sky.isDay(Sky.skyDarken(Math.cos(Sky.TAU * Sky.timeOfDay(m, lat, lon)), 0, 0))) n += 40;
        }
        return n;
    }

    @Test
    void everyPlaceHasMoreDayThanNightAllYear() {
        for (double lat = -90; lat <= 90; lat += 7.5) {
            for (double lon = -180; lon < 180; lon += 30) {
                for (double doy = 0; doy < FALL.yearDays(); doy += 14) {
                    int day = dayTicks(lat, lon, doy);
                    assertTrue(day > 12400, lat + ", " + lon + " on day " + doy + ": " + day);
                }
            }
        }
    }

    @Test
    void theFoundryHasADayOfItsOwn() {
        assertEquals(40, Sky.pole(FALL, 90, 0).altitude(), 1e-9, "the sky of 40 north");
        double longest = 0, shortest = 24000;
        for (double doy = 0; doy < FALL.yearDays(); doy += 7) {
            int day = dayTicks(90, 0, doy);
            longest = Math.max(longest, day);
            shortest = Math.min(shortest, day);
            View noon = Sky.view(FALL, 6000, doy, 90, 0), midnight = Sky.view(FALL, 18000, doy, 90, 0);
            assertTrue(noon.sunAltitude() > 45, "a high noon: " + noon.sunAltitude());
            assertEquals(11, Sky.skyDarken(midnight.sun().y(), 0, 0), "a dark midnight on day " + doy);
        }
        assertTrue(shortest > 12400 && longest > 14500 && longest < 16500, shortest + " to " + longest);
        // The map's compass holds there: the sun rises in the map's east and stands in its south at noon.
        assertTrue(Sky.view(FALL, 500, SPRING, 90, 0).sun().x() > 0.8);
        assertTrue(Sky.view(FALL, 6000, SPRING, 90, 0).sun().z() > 0.3);
    }

    @Test
    void theSkyIsContinuousOverTheFoundryAndTheStillPoint() {
        View pole = Sky.view(FALL, 3000, 50, 90, 0);
        for (double lon : new double[]{-120, 0, 45, 179}) {
            View near = Sky.view(FALL, 3000, 50, 90 - 1e-7, lon);
            assertDir(pole.sun(), near.sun(), 1e-5);
            assertDir(pole.sky().apply(1, 0, 0), near.sky().apply(1, 0, 0), 1e-5);
        }
        double lat = 45, hi = 60; // where the far side's meridian stands under the sky's pole
        while (hi - lat > 1e-12) {
            double mid = (lat + hi) / 2;
            if (mid + FALL.poleTurn() * Math.sin(Math.toRadians(mid)) < 90) lat = mid;
            else hi = mid;
        }
        assertEquals(51.2, lat, 0.5, "the still point");
        View still = Sky.view(FALL, 3000, 50, lat, 180);
        for (double[] d : new double[][]{{1e-7, 0}, {-1e-7, 0}, {0, 1e-7}, {0, -1e-7}}) {
            View near = Sky.view(FALL, 3000, 50, lat + d[0], 180 + d[1]);
            assertDir(still.sun(), near.sun(), 1e-5);
            assertDir(still.sky().apply(1, 0, 0), near.sky().apply(1, 0, 0), 1e-5);
        }
    }

    @Test
    void theFoundryOpensInTheMorningOnTheFirstOfSowing() {
        double firstOfSowing = Reckonings.FALL.monthIndex("sowing") * Reckonings.FALL.daysPerMonth();
        double alt = Sky.view(FALL, 0, firstOfSowing, 90, 0).sunAltitude();
        assertTrue(alt > 10 && alt < 20, "a morning sun: " + alt);
        assertTrue(Sky.isDay(Sky.skyDarken(Math.sin(Math.toRadians(alt)), 0, 0)));
    }

    @Test
    void aPlainSkyHasMidnightSunAndPolarNightAt80North() {
        for (long t = 0; t < 24000; t += 200) {
            assertTrue(Sky.view(PLAIN, t, FALL.summerSolstice(), 80, 30).sunAltitude() > 3);
            assertTrue(Sky.view(PLAIN, t, FALL.winterSolstice(), 80, 30).sunAltitude() < -3);
        }
    }

    @Test
    void daysLengthenTowardSummerAndThePole() {
        assertTrue(daylight(50, FALL.summerSolstice()) > daylight(50, SPRING));
        assertTrue(daylight(50, SPRING) > daylight(50, FALL.winterSolstice()));
        assertTrue(daylight(65, FALL.summerSolstice()) > daylight(50, FALL.summerSolstice()));
        // The southern hemisphere has its summer in Longnight.
        assertTrue(daylight(-50, FALL.winterSolstice()) > daylight(-50, FALL.summerSolstice()));
    }

    static int daylight(double lat, double doy) {
        int n = 0;
        for (long t = 0; t < 24000; t += 10) if (Sky.view(FALL, t, doy, lat, 0).sun().y() > 0) n += 10;
        return n;
    }

    @Test
    void aDayIsOneTurn() {
        View a = Sky.view(FALL, 5000, 77, 33, -40), b = Sky.view(FALL, 29000, 77, 33, -40);
        for (Dir axis : new Dir[]{new Dir(1, 0, 0), new Dir(0, 1, 0), new Dir(0, 0, 1)}) {
            assertDir(a.sky().apply(axis), b.sky().apply(axis), 1e-9);
        }
    }

    @Test
    void theMoonMatchesVanillasPhases() {
        SkyCalibration flat = FALL.withTilt(0).withFlatMoon();
        for (int phase = 0; phase < 8; phase++) {
            long midnight = 18000 + 24000L * phase;
            assertEquals(phase, Sky.vanillaMoonPhase(midnight));
            View v = Sky.view(flat, midnight, SPRING, 0, 0);
            double elongation = Math.toDegrees(Math.acos(v.sun().dot(v.moon())));
            double want = Math.abs(((180 + 45 * phase) % 360 + 360) % 360);
            assertEquals(Math.min(want, 360 - want), elongation, 1e-6, "phase " + phase);
        }
        View full = Sky.view(flat, 18000, SPRING, 0, 0);
        assertDir(full.sun().scale(-1), full.moon(), 1e-9);
        assertTrue(full.moon().y() > 0.99, "the full moon is overhead at midnight");
    }

    @Test
    void theMoonLeavesTheEclipticByItsInclination() {
        double most = 0;
        for (long t = 0; t < 24000 * 8; t += 300) {
            var m = Sky.at(FALL, t, 40);
            most = Math.max(most, Math.abs(Math.toDegrees(m.moonLatitude())));
        }
        assertEquals(FALL.moonInclination(), most, 0.05);
    }

    @Test
    void darknessIsVanillasFormula() {
        for (double tod = 0; tod < 1; tod += 0.001) {
            double cos = Math.cos(tod * Sky.TAU);
            int vanilla = (int) ((1.0 - (0.5 + 2.0 * Math.max(-0.25, Math.min(0.25, cos)))) * 11.0);
            assertEquals(vanilla, Sky.skyDarken(cos, 0, 0), 1, "at " + tod);
        }
        assertEquals(0, Sky.skyDarken(1, 0, 0));
        assertEquals(11, Sky.skyDarken(-1, 0, 0));
    }

    @Test
    void sleepEndsAsVanillasDoesOnThePrimeMeridian() {
        for (long night : new long[]{12600, 13000, 18000, 23000}) {
            long t = Sky.ticksToMorning(FALL, night, SPRING, 0, 0, 24000);
            assertEquals(24000, night + t, 1, "vanilla wakes at 24,000, from " + night);
        }
        assertEquals(12.4, Math.toDegrees(Math.asin(Sky.WAKING_SUN)), 0.05);
        assertEquals(18000, Sky.ticksToMorning(FALL, 6000, SPRING, 0, 0, 24000), 1, "asleep by day: the next morning");
    }

    @Test
    void sleepWaitsForTheLocalMorning() {
        // 90° E is a quarter-day ahead: its morning comes 6,000 ticks sooner by the world clock.
        long t = Sky.ticksToMorning(FALL, 13000, SPRING, 0, 90, 24000);
        assertEquals(18000, 13000 + t, 1);
        // A low winter sun that never reaches 12.4°: wake at its highest, local noon.
        double winter = FALL.winterSolstice();
        long low = Sky.ticksToMorning(PLAIN, 14000, winter, 58, 0, 24000); // the sun peaks 8.6° up
        assertTrue(low > 0, "the low sun comes up");
        assertTrue(Sky.view(PLAIN, 14000 + low, winter + low / 24000.0, 58, 0).sunAltitude() < 12.4);
        assertEquals(6000, (14000 + low) % 24000, 60, "local noon");
        assertEquals(-1, Sky.ticksToMorning(PLAIN, 0, winter, 85, 0, 24000), "polar night");
    }

    @Test
    void duskIsWhenABedMayBeSleptIn() {
        // #1108: the prime meridian's equator at an equinox is vanilla's, whose beds open a little past 12,500.
        long t = Sky.ticksToDusk(FALL, 6000, SPRING, 0, 0, 24000);
        assertEquals(12542, 6000 + t, 120, "vanilla's dusk");
        assertEquals(0, Sky.ticksToDusk(FALL, 18000, SPRING, 0, 0, 24000), "already night");
        // 90° E is a quarter-day ahead: its dusk comes 6,000 ticks sooner by the world clock.
        assertEquals(6000 + t - 6000, 1000 + Sky.ticksToDusk(FALL, 1000, SPRING, 0, 90, 24000), 2);
        assertEquals(-1, Sky.ticksToDusk(PLAIN, 0, PLAIN.summerSolstice(), 85, 0, 24000), "polar day");
    }

    @Test
    void midnightIsTheLowestSun() {
        // The prime meridian's equator at an equinox is vanilla's: midnight at 18,000.
        assertEquals(18000, (6000 + Sky.ticksToMidnight(FALL, 6000, SPRING, 0, 0, 24000)) % 24000, 50);
        assertEquals(18000, (17000 + Sky.ticksToMidnight(FALL, 17000, SPRING, 0, 0, 24000)) % 24000, 50);
        // 90° E is a quarter-day ahead: its midnight comes 6,000 ticks sooner by the world clock.
        assertEquals(12000, (1000 + Sky.ticksToMidnight(FALL, 1000, SPRING, 0, 90, 24000)) % 24000, 50);
        // A polar summer: the sun never sets, so there is no night to bring.
        assertEquals(-1, Sky.ticksToMidnight(PLAIN, 0, PLAIN.summerSolstice(), 85, 0, 24000), "polar day");
    }

    @Test
    void theServersTimeOfDayIsTheViews() {
        for (double lat : new double[]{-70, -12, 0, 33, 66.6, 89}) {
            for (long t = 0; t < 24000; t += 1700) {
                var m = Sky.at(FALL, t, 101.3);
                assertEquals(Sky.view(m, lat, 47).timeOfDay(), Sky.timeOfDay(m, lat, 47), 1e-9, lat + " at " + t);
            }
        }
    }

    @Test
    void theVanillaViewIsVanillasSky() {
        for (long t = 0; t < 24000; t += 450) {
            View v = Sky.vanillaView(t);
            Rotation want = vanillaSky(t);
            for (Dir axis : new Dir[]{new Dir(1, 0, 0), new Dir(0, 1, 0), new Dir(0, 0, 1)}) {
                assertDir(want.apply(axis), v.sky().apply(axis), 1e-9);
            }
            assertDir(v.sun().scale(-1), v.moon(), 1e-12);
        }
    }

    @Test
    void theStarsWheelRoundThePole() {
        for (double lat : new double[]{-40, 0, 25, 70}) {
            double lon = 130;
            View a = Sky.view(PLAIN, 3000, 40, lat, lon), b = Sky.view(PLAIN, 11000, 40, lat, lon);
            assertEquals(lat, a.pole().altitude(), 1e-9, "the pole stands as high as the latitude");
            assertDir(Sky.view(FALL, 3000, 40, lat, lon).pole(), Sky.pole(FALL, lat, lon), 1e-12);
            if (Math.abs(lat) < 89) {
                Dir north = new Dir(-Math.sin(Math.toRadians(lon)), 0, -Math.cos(Math.toRadians(lon)));
                assertDir(north, a.pole().horizontal(), 1e-9);
            }
            assertDir(a.pole(), b.pole(), 1e-12);
            // A star keeps its distance from the pole as the sky turns.
            Dir star = new Dir(0.3, 0.7, -0.648).unit();
            assertEquals(a.sky().apply(star).dot(a.pole()), b.sky().apply(star).dot(b.pole()), 1e-3);
        }
    }

    @Test
    void aHeldSkyKeepsTheSunsBearing() {
        View v = Sky.view(FALL, 9000, 60, 40, 20);
        View h = Sky.held(v, -2.9, 1);
        assertEquals(-2.9, h.sunAltitude(), 1e-9);
        assertDir(v.sun().horizontal(), h.sun().horizontal(), 1e-9);
        assertEquals(v.sun().dot(v.moon()), h.sun().dot(h.moon()), 1e-9);
        assertEquals(v, Sky.held(v, -2.9, 0));
    }

    @Test
    void theQuaternionIsTheSameTurn() {
        Rotation r = Sky.view(FALL, 7777, 99, -31, 123).sky();
        double[] q = r.quaternion();
        Dir v = new Dir(0.3, -0.5, 0.81);
        // q v q* for unit q = (x, y, z, w)
        double x = q[0], y = q[1], z = q[2], w = q[3];
        Dir u = new Dir(x, y, z);
        Dir t = u.cross(v).scale(2);
        Dir rotated = v.plus(t.scale(w)).plus(u.cross(t));
        assertDir(r.apply(v), rotated, 1e-9);
    }
}

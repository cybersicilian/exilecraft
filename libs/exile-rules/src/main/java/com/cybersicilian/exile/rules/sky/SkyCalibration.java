package com.cybersicilian.exile.rules.sky;

import com.cybersicilian.exile.rules.calendar.Feast;
import com.cybersicilian.exile.rules.calendar.Reckoning;
import com.cybersicilian.exile.rules.calendar.Reckonings;

/**
 * What pins the sky to the game's clocks (docs/sky.md § Calibration). The planet turns once a Minecraft day; the sun
 * goes round the ecliptic once a calendar year; the moon goes round its phases once every {@code synodicMonth} days,
 * vanilla's eight, so its place in the sky always matches the phase vanilla draws.
 *
 * @param axialTilt       degrees between the spin axis and the orbit's pole (Earth's 23.44: Ian, 2026-12-01)
 * @param yearDays        days in a year: the calendar's (Serene Seasons' twelve sub-seasons)
 * @param winterSolstice  day of the year (0 is the 1st day's start) of the longest night, mid-day
 * @param synodicMonth    days from one full moon to the next
 * @param moonInclination degrees between the moon's orbit and the ecliptic
 * @param moonNode        ecliptic longitude (degrees) of the moon's ascending node
 * @param poleTurn        degrees the sky's pole is turned off the Foundry over it ({@link Sky#place}); none on the equator
 * @param sunSwing        how much of the sun's seasonal climb the sky shows, 0 to 1
 * @param sunLean         degrees the sun leans toward a place under the sky's pole, by the sine of its sky latitude
 */
public record SkyCalibration(double axialTilt, int yearDays, double winterSolstice, double synodicMonth,
                             double moonInclination, double moonNode, double poleTurn, double sunSwing, double sunLean) {
    /** Ticks in a day: one turn of the planet. Vanilla's, and fixed by its time-of-day curve. */
    public static final int DAY_TICKS = 24000;
    /** Vanilla's moon phases, one a day. */
    public static final int MOON_PHASES = 8;
    public static final double EARTH_TILT = 23.44;
    public static final double MOON_INCLINATION = 5.14;
    /**
     * More day than night everywhere (Ian, 2026-12-02; docs/sky.md § More day than night). The Foundry has the sky of
     * 40° north on the prime meridian's clock; half the seasonal climb and a 20° lean keep every place's shortest day
     * over half the clock. A turn under 57.3° keeps the prime meridian's sky latitudes in order.
     */
    public static final double POLE_TURN = 50, SUN_SWING = 0.5, SUN_LEAN = 20;

    /** The pack's sky: Earth's tilt, the Reckoning of the Fall's year with Hearthwatch the longest night. */
    public static final SkyCalibration FALL = of(Reckonings.FALL, "hearthwatch");

    public SkyCalibration {
        if (!(axialTilt >= 0 && axialTilt <= 90)) throw new IllegalArgumentException("axial tilt out of range: " + axialTilt);
        if (yearDays < 1) throw new IllegalArgumentException("a year needs days");
        if (!(synodicMonth > 0)) throw new IllegalArgumentException("a month needs days");
        if (!(moonInclination >= 0 && moonInclination <= 90)) throw new IllegalArgumentException("bad inclination");
        if (!(poleTurn >= 0 && poleTurn <= 57)) throw new IllegalArgumentException("pole turn out of range: " + poleTurn);
        if (!(sunSwing >= 0 && sunSwing <= 1)) throw new IllegalArgumentException("sun swing out of range: " + sunSwing);
        if (!(sunLean >= 0 && sunLean + sunSwing * axialTilt <= 90)) throw new IllegalArgumentException("sun lean out of range: " + sunLean);
    }

    /**
     * Earth's tilt on a calendar whose longest night is the given feast. The two equinoxes and the other solstice
     * follow a quarter-year apart (in the Reckoning of the Fall: the 7th of Sowing, Highsun and Leaffall).
     */
    public static SkyCalibration of(Reckoning reckoning, String longestNightFeast) {
        Feast f = reckoning.feast(longestNightFeast);
        double solstice = f.month() * reckoning.daysPerMonth() + f.day() - 1 + 0.5;
        return new SkyCalibration(EARTH_TILT, reckoning.yearDays(), solstice, MOON_PHASES, MOON_INCLINATION, 0,
                POLE_TURN, SUN_SWING, SUN_LEAN);
    }

    /** This calibration with another tilt. */
    public SkyCalibration withTilt(double degrees) {
        return new SkyCalibration(degrees, yearDays, winterSolstice, synodicMonth, moonInclination, moonNode, poleTurn,
                sunSwing, sunLean);
    }

    /** This calibration with the moon's orbit laid flat on the ecliptic. */
    public SkyCalibration withFlatMoon() {
        return new SkyCalibration(axialTilt, yearDays, winterSolstice, synodicMonth, 0, moonNode, poleTurn, sunSwing,
                sunLean);
    }

    /** This calibration with a planet's plain sky: the pole over the Foundry, the whole seasonal climb and no lean. */
    public SkyCalibration plain() {
        return new SkyCalibration(axialTilt, yearDays, winterSolstice, synodicMonth, moonInclination, moonNode, 0, 1, 0);
    }

    /** Day of the year of the spring equinox, a quarter-year after the longest night. */
    public double springEquinox() {
        return floorMod(winterSolstice + yearDays / 4.0, yearDays);
    }

    /** Day of the year of the longest day. */
    public double summerSolstice() {
        return floorMod(winterSolstice + yearDays / 2.0, yearDays);
    }

    static double floorMod(double a, double m) {
        double r = a % m;
        return r < 0 ? r + m : r;
    }
}

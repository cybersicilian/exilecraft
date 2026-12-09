package com.cybersicilian.exile.rules.survey;

import java.util.Locale;
import java.util.Set;

/**
 * What the instruments a player carries read (Ian, 2026-12-02: position and direction come from technology, shown on
 * real instruments). A compass gives the way you face, a watch the local hour, a depth meter your height; a sextant
 * fixes latitude and longitude to a degree by the sun, a theodolite to a hundredth, both by the stars once you have a
 * star chart; a GPS fixes them anywhere on the globe. Pure, so the rules are tested without the game.
 */
public final class Readings {
    private Readings() {}

    /** The loops of the instrument roll, in order. */
    public enum Instrument {
        COMPASS, WATCH, DEPTH, SEXTANT, THEODOLITE, STAR_CHART, GPS;

        public String id() { return name().toLowerCase(Locale.ROOT); }
    }

    /**
     * What the place allows: {@code north} a needle points somewhere here, {@code globe} the place is on the globe,
     * {@code openSky} nothing overhead, {@code day} the sun is up, {@code clear} no rain.
     */
    public record Sight(boolean north, boolean globe, boolean openSky, boolean day, boolean clear) {}

    private static final String[] POINTS = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};

    /** No fix: nothing carried reads latitude and longitude here. */
    public static final int NO_FIX = -1;

    /** Whether an instrument you carry has anything to read here. */
    public static boolean reads(Instrument i, Set<Instrument> carried, Sight s) {
        if (!carried.contains(i)) return false;
        return switch (i) {
            case COMPASS, WATCH -> s.north();
            case DEPTH -> true;
            case SEXTANT, THEODOLITE -> s.globe() && s.openSky() && s.clear() && (s.day() || carried.contains(Instrument.STAR_CHART));
            case STAR_CHART -> s.globe() && s.openSky() && s.clear() && !s.day();
            case GPS -> s.globe();
        };
    }

    /** Decimals of latitude and longitude one instrument gives, or {@link #NO_FIX}. */
    public static int decimals(Instrument i, Set<Instrument> carried, Sight s) {
        if (!reads(i, carried, s)) return NO_FIX;
        return switch (i) {
            case SEXTANT -> 0;
            case THEODOLITE, GPS -> 2;
            default -> NO_FIX;
        };
    }

    /** A heading (0 north, clockwise): the nearest of eight points, or degrees once a theodolite reads the card. */
    public static String heading(double degrees, boolean fine) {
        double d = ((degrees % 360) + 360) % 360;
        if (fine) return Math.round(d) % 360 + "\u00b0";
        return POINTS[(int) Math.round(d / 45) % 8];
    }

    /** The hour of a time of day as the game counts it (0 at noon, 0.5 at midnight). */
    public static String clock(double timeOfDay) {
        int minutes = minutes(timeOfDay);
        return String.format(Locale.ROOT, "%02d:%02d", minutes / 60, minutes % 60);
    }

    /** Minutes since midnight. */
    public static int minutes(double timeOfDay) {
        return Math.floorMod((int) Math.floor((timeOfDay + 0.5) * 1440), 1440);
    }

    /** Dead Reckoning (Precision): game ticks a fix is kept after the sky closes, one minute. */
    public static final long KEPT_FIX_TICKS = 1_200;

    /**
     * Whether a fix last taken at {@code fixedAt} still shows at {@code now}: only with Dead Reckoning, never before it
     * was taken, and no longer than {@link #KEPT_FIX_TICKS}.
     */
    public static boolean keepsFix(boolean deadReckoning, long fixedAt, long now) {
        return deadReckoning && now >= fixedAt && now - fixedAt <= KEPT_FIX_TICKS;
    }
}

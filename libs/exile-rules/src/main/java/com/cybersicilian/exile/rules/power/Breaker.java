package com.cybersicilian.exile.rules.power;

/**
 * A breaker on an FE line (#1117, Satisfactory's fuses; docs/progression/design-calls-factory-games.md row 11): the
 * Create stress lesson carried to electricity. Current comes in on the line side and goes out on the load side. A
 * tick is <b>short</b> when current flowed, the load took all of it and still wanted more: the load draws more than
 * the line supplies, storage upstream included (a battery on the line side discharges through the breaker, so it
 * counts as supply). Strain climbs one a short tick and eases one a fed tick; at {@value #TRIP_STRAIN} the breaker
 * trips and passes nothing until someone throws it back. A dead line (no current at all) never trips it: there is
 * nothing to overload. Pure: no Minecraft classes.
 */
public final class Breaker {
    /** FE a tick one breaker passes: one wire connection's rate (20 MW). More than that is an overload too. */
    public static final int RATED_FE = 10_000;
    /** Strain at which it trips: ten seconds of steady overload, so a machine filling its buffer at start-up rides through. */
    public static final int TRIP_STRAIN = 200;
    /** Strain past which it crackles, the warning before it trips. */
    public static final int WARN_STRAIN = TRIP_STRAIN / 2;

    private Breaker() {}

    /** An offer one above the limit distinguishes a full line from an overloaded one. Never transfer the extra FE. */
    public static final int PROBE_FE = RATED_FE + 1;

    /** Pulling from the bottom cannot open a fresh input budget before the next breaker tick. */
    public static int room(int held, int drawn) {
        return Math.max(0, RATED_FE - held - drawn);
    }

    /** Compare the first demand reading with what actually passed, including earlier pulls. */
    public static boolean overloaded(int passed, int left, int demand) {
        return isShort(passed, left, demand - passed);
    }

    public static boolean cleared(int supply, int demand) {
        return demand <= Math.min(supply, RATED_FE);
    }

    /** Whether a tick is short: {@code passed} FE went through, {@code left} stayed in the breaker, the load still wanted {@code wanted}. */
    public static boolean isShort(int passed, int left, int wanted) {
        return passed > 0 && left <= 0 && wanted > 0;
    }

    /** Strain after one tick. */
    public static int strain(int strain, boolean isShort) {
        return isShort ? Math.min(TRIP_STRAIN, strain + 1) : Math.max(0, strain - 1);
    }

    /** Whether this strain trips the breaker. */
    public static boolean trips(int strain) { return strain >= TRIP_STRAIN; }
}

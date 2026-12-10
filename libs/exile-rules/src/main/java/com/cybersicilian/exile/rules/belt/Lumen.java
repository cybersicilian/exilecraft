package com.cybersicilian.exile.rules.belt;

/**
 * The Lumen (#2419, docs/plans/belt-power.md § Mk3, Act 9): a Lumen Lens fed by a laser beam projects a straight channel
 * of solid light that carries items, creatures, fluids and gases. These are its numbers and its timing, free of the game:
 * Exile Core's {@code power/lumen} applies them.
 *
 * <ul>
 *   <li><b>Reach:</b> {@value #REACH} cells from the lens; a Laser Mirror turns it 90 degrees and keeps three quarters of
 *       the reach left ({@link #afterTurn}).</li>
 *   <li><b>Speed:</b> a sprint, {@value #SPEED_PER_TICK} blocks a tick (5.6 blocks/s), for everything it carries.</li>
 *   <li><b>Power:</b> {@value #BEAM_FE_PER_TICK} FE/t of beam (about 200 kW) at any length, from the shot landing now; no
 *       light is stored ({@link #lit}).</li>
 *   <li><b>Collapse:</b> when the beam stops, {@value #WARN_TICKS} ticks of flicker and hum, then out ({@link #phase}).
 *       While it flickers it still carries, so a player always has the 2 seconds to step off.</li>
 * </ul>
 */
public final class Lumen {
    /** Cells a lumen reaches from its lens, before turns (default; tune in play). */
    public static final int REACH = 32;
    /** Blocks a carried thing travels each tick: 5.6 blocks/s, a sprint. */
    public static final double SPEED_PER_TICK = 0.28;
    /** The lens's need, FE/t of beam: about 200 kW, the beam face's full draw (#2386). */
    public static final int BEAM_FE_PER_TICK = (int) BeltDrive.BEAM_FE_AT_MAX_RPM;
    /** The flicker before a lumen goes out: 2 seconds. */
    public static final int WARN_TICKS = 40;
    /** Least spacing between two things fed in at one end, in blocks: one stack or one parcel a block. */
    public static final double GAP = 1.0;
    /** A fluid or gas parcel fed in at once, mB. */
    public static final int PARCEL_MB = 1000;
    /** Most turns a lumen takes, as the laser grid's mirror hops. */
    public static final int MAX_TURNS = 8;

    /** A lumen's state: dark, carrying, or carrying on its 2-second warning. */
    public enum Phase { OUT, LIT, FLICKER }

    private Lumen() {}

    /** Reach left after a mirror turn, from {@code remaining} cells: a quarter is lost, the loss rounded up. */
    public static int afterTurn(int remaining) {
        return Math.max(0, remaining - (remaining + 3) / 4);
    }

    /**
     * Whether the beam lights the lens on tick {@code now}, its last shot of {@code shot} FE having landed on tick
     * {@code landed} (negative: never): fresh ({@link BeltDrive#BEAM_LIT_TICKS}) and covering {@link #BEAM_FE_PER_TICK}.
     */
    public static boolean lit(long now, long landed, long shot) {
        if (landed < 0 || now < landed || now - landed >= BeltDrive.BEAM_LIT_TICKS) return false;
        return shot >= BEAM_FE_PER_TICK;
    }

    /**
     * The lumen's phase on tick {@code now}: lit while the beam lights it, flickering for {@link #WARN_TICKS} after the
     * last tick it was lit ({@code lastLit}, negative: never), else out.
     */
    public static Phase phase(boolean lit, long now, long lastLit) {
        if (lit) return Phase.LIT;
        if (lastLit >= 0 && now >= lastLit && now - lastLit < WARN_TICKS) return Phase.FLICKER;
        return Phase.OUT;
    }

    /**
     * Where a carried thing is on tick {@code now}, in blocks from the lens: it was at {@code from} on tick {@code since}
     * and moves at {@link #SPEED_PER_TICK} toward the far end ({@code reversed}: toward the lens), held between 0 and
     * {@code length}.
     */
    public static double at(double from, long since, long now, double length, boolean reversed) {
        double moved = SPEED_PER_TICK * Math.max(0, now - since);
        double d = reversed ? from - moved : from + moved;
        return Math.max(0, Math.min(length, d));
    }

    /** Whether a thing at {@code at} blocks has arrived at its end of a lumen {@code length} long. */
    public static boolean arrived(double at, double length, boolean reversed) {
        return reversed ? at <= 0 : at >= length;
    }
}

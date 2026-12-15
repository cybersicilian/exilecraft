package com.cybersicilian.exile.rules.boss;

/**
 * Draught, the Slag Regent's lever (#1130, {@code docs/bosses/07-slag-regent.md}). The lever is a condition: <b>a flue
 * is choked when its top has no open air</b>, so a shut damper, a block or a sail laid over the stack, a slab a
 * contraption swings across or anything else solid counts, however it got there. The Regent counts its open flues and
 * this rule turns the count into how much damage it takes, when it gutters, and when it fights back.
 *
 * <p>With every flue open it takes {@link #ALL_OPEN_TAKEN} of each hit, rising as flues choke ({@link #taken}).
 * Choking the last open flue makes it <b>gutter</b> for {@link #GUTTER_TICKS} ticks, taking {@link #GUTTER_TAKEN}
 * times damage; then it draws a {@link #BACKDRAFT_TELL}-tick breath and the backdraft blows every flue open. While
 * some flues are choked and it isn't guttering, it <b>stokes</b> every {@link #STOKE_PERIOD} ticks: a
 * {@link #STOKE_TELL}-tick tell aimed at one choked flue, then that flue blows open. A Regent with no flues (one
 * spawned from an egg, or on ground where none could stand) takes plain damage and never gutters.
 *
 * <p>The stoke's period and the gutter's length are the plan's by default; the fight sets its own as it goes
 * ({@link #pace}: a stoke every 200 ticks once tapped, every 160 with a 60-tick gutter in the Overpour).
 */
public final class Draught {
    public static final double ALL_OPEN_TAKEN = 0.35;
    public static final double GUTTER_TAKEN = 2.0;
    public static final int GUTTER_TICKS = 100;
    public static final int BACKDRAFT_TELL = 40;
    public static final int STOKE_PERIOD = 300;
    public static final int STOKE_TELL = 20;
    /** Damage taken by share of flues still open: all, three quarters, half, a quarter (the plan's four-flue table). */
    private static final double[][] TAKEN = {{1.0, ALL_OPEN_TAKEN}, {0.75, 0.5}, {0.5, 0.7}, {0.25, 0.9}, {0.0, 1.0}};

    public enum State { DRAWING, GUTTERING, BACKDRAFT }

    public enum Event { NONE, GUTTER, BACKDRAFT_TELL, BACKDRAFT, STOKE_TELL, STOKE }

    private State state = State.DRAWING;
    private int stateTicks;
    private int stokeTimer;
    private boolean stokeTold;
    private int stokePeriod = STOKE_PERIOD;
    private int gutterTicks = GUTTER_TICKS;
    private int flues;
    private int open;

    public State state() {
        return state;
    }

    public int flues() {
        return flues;
    }

    public int open() {
        return open;
    }

    /**
     * Sets how often it stokes and how long it gutters, from now on (each at least its tell's length and a tick). A
     * stoke already counted past the new period comes at once, its tell first.
     */
    public void pace(int stokeEvery, int gutterFor) {
        stokePeriod = Math.max(STOKE_TELL + 1, stokeEvery);
        gutterTicks = Math.max(1, gutterFor);
    }

    public int stokePeriod() {
        return stokePeriod;
    }

    public int gutterTicks() {
        return gutterTicks;
    }

    /** The damage share it takes now. */
    public double damageTaken() {
        return state == State.GUTTERING ? GUTTER_TAKEN : taken(open, flues);
    }

    /**
     * The damage share for {@code open} of {@code flues} open, straight from the plan's table at four flues and
     * read between its rows for other counts. No flues: plain damage.
     */
    public static double taken(int open, int flues) {
        if (flues <= 0) {
            return 1.0;
        }
        double share = Math.max(0.0, Math.min(1.0, open / (double) flues));
        for (int i = 1; i < TAKEN.length; i++) {
            double[] hi = TAKEN[i - 1];
            double[] lo = TAKEN[i];
            if (share >= lo[0]) {
                double t = (share - lo[0]) / (hi[0] - lo[0]);
                return lo[1] + t * (hi[1] - lo[1]);
            }
        }
        return 1.0;
    }

    /**
     * Whether a cell's collision footprint stops air rising through it: it spans the whole cell across both
     * horizontal axes (a full block, a slab, a shut trapdoor or a flat sail does; an open trapdoor, a fence or a
     * torch doesn't). Bounds are the shape's extents in the cell, 0 to 1; {@code empty} for no collision at all.
     */
    public static boolean blocksAir(boolean empty, double minX, double maxX, double minZ, double maxZ) {
        final double edge = 1.0E-3;
        return !empty && minX <= edge && maxX >= 1 - edge && minZ <= edge && maxZ >= 1 - edge;
    }

    /** One tick, given the flues counted now. The boss acts on the event (for STOKE it picks a choked flue). */
    public Event tick(int openNow, int fluesNow) {
        flues = Math.max(0, fluesNow);
        open = Math.max(0, Math.min(flues, openNow));
        stateTicks++;
        if (flues == 0) {
            state = State.DRAWING;
            return Event.NONE;
        }
        switch (state) {
            case DRAWING -> {
                if (open == 0) {
                    stokeTold = false;
                    enter(State.GUTTERING);
                    return Event.GUTTER;
                }
                if (open < flues) {
                    stokeTimer++;
                    if (!stokeTold && stokeTimer >= stokePeriod - STOKE_TELL) {
                        stokeTold = true; // told once, and always STOKE_TELL ticks before it, whatever the pace became
                        stokeTimer = stokePeriod - STOKE_TELL;
                        return Event.STOKE_TELL;
                    }
                    if (stokeTimer >= stokePeriod) {
                        stokeTimer = 0;
                        stokeTold = false;
                        return Event.STOKE;
                    }
                } else {
                    stokeTimer = 0;
                    stokeTold = false;
                }
            }
            case GUTTERING -> {
                if (stateTicks >= gutterTicks) {
                    enter(State.BACKDRAFT);
                    return Event.BACKDRAFT_TELL;
                }
            }
            case BACKDRAFT -> {
                if (stateTicks >= BACKDRAFT_TELL) {
                    enter(State.DRAWING);
                    stokeTimer = 0;
                    stokeTold = false;
                    return Event.BACKDRAFT;
                }
            }
        }
        return Event.NONE;
    }

    /** Whether it is guttering or drawing a backdraft: it stands and doesn't attack. */
    public boolean stands() {
        return state != State.DRAWING;
    }

    private void enter(State next) {
        state = next;
        stateTicks = 0;
    }
}

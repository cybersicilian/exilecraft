package com.cybersicilian.exile.rules.boss;

/**
 * Thermal shock, the Foundry Keeper's lever (#1130, {@code docs/bosses/06-foundry-keeper.md}): a heat meter for
 * something made of cast iron. The lever is a condition, not a key: <b>the Keeper is quenched when water, or anything
 * cold, reaches it while it glows white</b>. Whatever makes that true pulls it (a sluice, a bucket, a Create pipe or
 * spout, a water or frost spell, ice, a snowball), so the boss tells this meter "cold reached you" and never asks how.
 *
 * <p>Heat climbs a point a second (two from phase two) and by {@link #POUR_HEAT} for each pour. At {@link #WHITE_HOT}
 * it glows white: it takes half damage and pours faster. Cold at {@link #QUENCH_AT} heat or more quenches it (a
 * {@link #STAGGER_TICKS} stagger, then {@link #BRITTLE_TICKS} brittle, taking {@link #BRITTLE_TAKEN} times damage,
 * no pours, heat back to 0); cold below that only steams it ({@link #STEAM_COOL} heat off). Left white-hot for
 * {@link #WHITE_HOT_TICKS} ticks it plants and blows out after a {@link #BLOWOUT_TELL}-tick tell, which a quench
 * cancels; then heat falls to {@link #AFTER_BLOWOUT}. Cold counts once per {@link #DOUSE_COOLDOWN} ticks, so a pipe
 * left running steams it every second rather than every tick.
 */
public final class ThermalShock {
    public static final int WHITE_HOT = 100;
    public static final int QUENCH_AT = 80;
    public static final int POUR_HEAT = 25;
    public static final int STEAM_COOL = 20;
    public static final int WHITE_HOT_TICKS = 300;
    public static final int BLOWOUT_TELL = 40;
    public static final int AFTER_BLOWOUT = 40;
    public static final int STAGGER_TICKS = 30;
    public static final int BRITTLE_TICKS = 200;
    public static final int DOUSE_COOLDOWN = 20;
    public static final double WHITE_HOT_TAKEN = 0.5;
    public static final double BRITTLE_TAKEN = 1.6;

    /** Where the iron is: working heat, glowing white, planted for a blowout, staggered by a quench, brittle. */
    public enum State { WORKING, WHITE_HOT, BLOWING, STAGGERED, BRITTLE }

    /** What a tick or a douse changed, for the boss to show. */
    public enum Event { NONE, WHITE_HOT, BLOWOUT_TELL, BLOWOUT, STEAMED, QUENCHED, BRITTLE, COOLED }

    private int heat;
    private State state = State.WORKING;
    private int stateTicks;
    private int douseCooldown;
    private int secondTicks;

    public int heat() {
        return heat;
    }

    public State state() {
        return state;
    }

    /** Ticks spent in the current state. */
    public int stateTicks() {
        return stateTicks;
    }

    /** Whether the iron glows white (planted for a blowout counts). */
    public boolean whiteHot() {
        return state == State.WHITE_HOT || state == State.BLOWING;
    }

    /** Whether cold now would quench rather than only steam: the glow players read for the timing. */
    public boolean quenchable() {
        return heat >= QUENCH_AT && (state == State.WORKING || whiteHot());
    }

    /** Pours and their heat stop while it is staggered or brittle. */
    public boolean canPour() {
        return state != State.STAGGERED && state != State.BRITTLE;
    }

    /** Staggered and planted are the windows when it stands still and swings at nobody. */
    public boolean stands() {
        return state == State.STAGGERED || state == State.BLOWING;
    }

    /** The share of damage it takes: half while white-hot, more while brittle. */
    public double damageTaken() {
        return switch (state) {
            case WHITE_HOT, BLOWING -> WHITE_HOT_TAKEN;
            case BRITTLE -> BRITTLE_TAKEN;
            default -> 1.0;
        };
    }

    /** A pour adds heat (a double pour passes its own amount). */
    public Event pour(int amount) {
        if (!canPour()) {
            return Event.NONE;
        }
        return addHeat(amount);
    }

    /** One server tick; {@code phase} 2 and up doubles the steady climb. */
    public Event tick(int phase) {
        stateTicks++;
        if (douseCooldown > 0) {
            douseCooldown--;
        }
        switch (state) {
            case WORKING -> {
                if (++secondTicks >= 20) {
                    secondTicks = 0;
                    return addHeat(phase >= 2 ? 2 : 1);
                }
            }
            case WHITE_HOT -> {
                if (stateTicks >= WHITE_HOT_TICKS) {
                    enter(State.BLOWING);
                    return Event.BLOWOUT_TELL;
                }
            }
            case BLOWING -> {
                if (stateTicks >= BLOWOUT_TELL) {
                    heat = AFTER_BLOWOUT;
                    enter(State.WORKING);
                    return Event.BLOWOUT;
                }
            }
            case STAGGERED -> {
                if (stateTicks >= STAGGER_TICKS) {
                    enter(State.BRITTLE);
                    return Event.BRITTLE;
                }
            }
            case BRITTLE -> {
                if (stateTicks >= BRITTLE_TICKS) {
                    enter(State.WORKING);
                    return Event.COOLED;
                }
            }
        }
        return Event.NONE;
    }

    /**
     * Cold reached it. At quench heat this quenches it (a blowout in its tell is cancelled); below, it steams. While
     * staggered or brittle, or within the cooldown of the last douse, nothing happens.
     */
    public Event douse() {
        if (douseCooldown > 0 || !canPour()) {
            return Event.NONE;
        }
        douseCooldown = DOUSE_COOLDOWN;
        if (heat >= QUENCH_AT) {
            heat = 0;
            enter(State.STAGGERED);
            return Event.QUENCHED;
        }
        heat = Math.max(0, heat - STEAM_COOL);
        return Event.STEAMED;
    }

    private Event addHeat(int amount) {
        if (state != State.WORKING) {
            return Event.NONE; // white heat is already the top of the meter
        }
        heat = Math.min(WHITE_HOT, heat + amount);
        if (heat >= WHITE_HOT) {
            enter(State.WHITE_HOT);
            return Event.WHITE_HOT;
        }
        return Event.NONE;
    }

    private void enter(State next) {
        state = next;
        stateTicks = 0;
        secondTicks = 0;
    }

    /** Restores a saved meter (heat, state ordinal, ticks in state). */
    public void load(int savedHeat, int stateOrdinal, int ticksInState) {
        heat = Math.max(0, Math.min(WHITE_HOT, savedHeat));
        State[] states = State.values();
        state = stateOrdinal >= 0 && stateOrdinal < states.length ? states[stateOrdinal] : State.WORKING;
        stateTicks = Math.max(0, ticksInState);
    }
}

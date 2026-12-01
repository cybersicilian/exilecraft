package com.cybersicilian.exile.rules.lockpick;

import java.util.Arrays;
import java.util.SplittableRandom;
import java.util.function.DoubleSupplier;

/**
 * One attempt at a pin-tumbler lock (#1431), played on the server; the client only draws what a picker could see and
 * feel. The cylinder's pins come from the lock's own seed, so the same lock always has the same pins and a picker who
 * remembers them does better next time.
 *
 * <p>Tension is held throughout. Exactly one unset pin binds at a time, in the lock's binding order. Lifting a pin
 * costs one lift of tension: a pin that doesn't bind springs back ({@link Feel#SPRING}); the binding pin rises a notch
 * ({@link Feel#STIFF}) and at its shear notch sets ({@link Feel#CLICK}), and the next pin binds. A spool pin gives a
 * false set a notch early ({@link Feel#FALSE_SET}, which feels exactly like a click). When tension runs out, or a pin
 * oversets, every pin drops ({@link Feel#SLIP}, {@link Feel#OVERSET}): the pick wears and the attempt starts over
 * with full tension. When the last pin sets the plug turns ({@link Feel#OPEN}).
 */
public final class PickSession {
    /** What the pick feels after a lift. */
    public enum Feel {
        /** Not the binding pin: it springs back down. */
        SPRING,
        /** The binding pin rose a notch and still resists. */
        STIFF,
        /** The binding pin set at the shear line; the next pin binds. */
        CLICK,
        /** A spool pin's false set: feels like a click, but the pin still binds. */
        FALSE_SET,
        /** The pin was already set: nothing happens and no tension is spent. */
        ALREADY_SET,
        /** The pin went past the shear line: every pin drops. */
        OVERSET,
        /** The tension wrench slipped: every pin drops. */
        SLIP,
        /** The last pin set and the plug turned. */
        OPEN;

        /** What a picker can tell: a false set is felt as a click. */
        public Feel felt() { return this == FALSE_SET ? CLICK : this; }

        /** Whether the pins dropped (the pick wears). */
        public boolean dropped() { return this == OVERSET || this == SLIP; }
    }

    private final LockRules.Difficulty difficulty;
    private final int[] height;
    private final boolean[] spool;
    private final int[] order;
    private final int[] lift;
    private final boolean[] set;
    private int next;
    private int tension;
    private boolean open;
    private int drops;

    private PickSession(LockRules.Difficulty difficulty, int[] height, boolean[] spool, int[] order) {
        this.difficulty = difficulty;
        this.height = height;
        this.spool = spool;
        this.order = order;
        this.lift = new int[height.length];
        this.set = new boolean[height.length];
        this.tension = difficulty.tension();
    }

    /** The lock with this seed, as a picker with this difficulty meets it. */
    public static PickSession of(long lockSeed, LockRules.Difficulty difficulty) {
        LockTier tier = difficulty.tier();
        SplittableRandom r = new SplittableRandom(lockSeed);
        int n = tier.pins;
        int[] height = new int[n];
        for (int i = 0; i < n; i++) height[i] = 1 + r.nextInt(tier.maxHeight);
        int[] order = new int[n];
        for (int i = 0; i < n; i++) order[i] = i;
        for (int i = n - 1; i > 0; i--) {
            int j = r.nextInt(i + 1), t = order[i];
            order[i] = order[j];
            order[j] = t;
        }
        boolean[] spool = new boolean[n];
        // Spools sit in the pins set last, where a false set costs the most; a spool needs a notch below its shear.
        for (int k = 0; k < Math.min(tier.spools, n); k++) {
            int pin = order[n - 1 - k];
            spool[pin] = true;
            height[pin] = Math.max(2, height[pin]);
        }
        return new PickSession(difficulty, height, spool, order);
    }

    /** Lifts {@code pin} one notch; {@code roll} gives a number in [0, 1) for the overset chance. */
    public Feel lift(int pin, DoubleSupplier roll) {
        if (pin < 0 || pin >= height.length) throw new IllegalArgumentException("no pin " + pin);
        if (open) return Feel.OPEN;
        if (set[pin]) return Feel.ALREADY_SET;
        Feel feel;
        if (pin != order[next]) {
            if (difficulty.freeSprings()) return Feel.SPRING;
            tension--;
            feel = Feel.SPRING;
        } else {
            tension--;
            lift[pin]++;
            if (lift[pin] >= height[pin]) {
                if (difficulty.overset() > 0 && roll.getAsDouble() < difficulty.overset()) {
                    drop();
                    return Feel.OVERSET;
                }
                set[pin] = true;
                if (++next == height.length) {
                    open = true;
                    return Feel.OPEN;
                }
                feel = Feel.CLICK;
            } else {
                feel = spool[pin] && lift[pin] == height[pin] - 1 ? Feel.FALSE_SET : Feel.STIFF;
            }
        }
        if (tension <= 0) {
            drop();
            return Feel.SLIP;
        }
        return feel;
    }

    private void drop() {
        Arrays.fill(lift, 0);
        Arrays.fill(set, false);
        next = 0;
        tension = difficulty.tension();
        drops++;
    }

    public LockRules.Difficulty difficulty() { return difficulty; }

    public int pins() { return height.length; }

    /** How many notches each pin is lifted (what a picker sees of the key pins). */
    public int[] lifts() { return lift.clone(); }

    /** Pins that look set at the shear line: the set ones and any spool in its false set. */
    public boolean[] looksSet() {
        boolean[] out = set.clone();
        for (int i = 0; i < out.length; i++) if (spool[i] && !set[i] && lift[i] == height[i] - 1 && lift[i] > 0) out[i] = true;
        return out;
    }

    public int tension() { return tension; }

    public boolean open() { return open; }

    /** Times the pins have dropped this attempt (each wears the pick). */
    public int drops() { return drops; }

    /** The pin binding now, or -1 once open. Server side only: never sent to the picker's client. */
    public int binding() { return open ? -1 : order[next]; }

    /** The pin's shear notch. Server side only, for tests and tools. */
    public int height(int pin) { return height[pin]; }

    /** Whether the pin is a spool. Server side only, for tests and tools. */
    public boolean spool(int pin) { return spool[pin]; }
}

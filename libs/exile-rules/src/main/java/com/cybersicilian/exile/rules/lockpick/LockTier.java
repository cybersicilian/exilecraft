package com.cybersicilian.exile.rules.lockpick;

import java.util.Locale;
import java.util.Optional;

/**
 * A lock's make, one per pack metal whose role fits a lock (docs/progression/material-roles.md), each with its own
 * verb in the pick rather than a bigger number:
 * <ul>
 *   <li>{@link #IRON}: a warded lock, iron's plain baseline. Three pins that never overset: find the binding pin and
 *       lift it home.</li>
 *   <li>{@link #BRASS}: a tumbler lock, brass's precision mechanism. Five tight pins; lifting one home can overset it
 *       and drop the lot.</li>
 *   <li>{@link #STEEL}: a tempered lock, steel's temper. Brass's tumblers plus spool pins that give a false set: a
 *       click a notch early that looks home but is not.</li>
 * </ul>
 */
public enum LockTier {
    IRON(3, 3, 9, 0.0, 0, 1),
    BRASS(5, 4, 18, 0.2, 0, 1),
    STEEL(5, 4, 20, 0.25, 2, 2);

    /** Pins in the cylinder. */
    public final int pins;
    /** The highest a pin's shear notch sits (1 to this). */
    public final int maxHeight;
    /** Lifts the pick has before the tension wrench slips, before skill. */
    public final int tension;
    /** The chance a pin lifted home oversets, before skill. */
    public final double overset;
    /** Spool pins among the pins (false sets). */
    public final int spools;
    /** Durability a pick loses each time the pins drop. */
    public final int wear;

    LockTier(int pins, int maxHeight, int tension, double overset, int spools, int wear) {
        this.pins = pins;
        this.maxHeight = maxHeight;
        this.tension = tension;
        this.overset = overset;
        this.spools = spools;
        this.wear = wear;
    }

    public String id() { return name().toLowerCase(Locale.ROOT); }

    public static Optional<LockTier> byId(String id) {
        for (LockTier t : values()) if (t.id().equalsIgnoreCase(id)) return Optional.of(t);
        return Optional.empty();
    }
}

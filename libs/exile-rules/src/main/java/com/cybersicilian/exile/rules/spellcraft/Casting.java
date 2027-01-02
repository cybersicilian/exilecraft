package com.cybersicilian.exile.rules.spellcraft;

import java.util.Optional;
import java.util.Set;

/**
 * The small casting rules (docs/progression/spellcraft.md, Casting feel, and Learning and charges): dual-casting,
 * fallen stars, mana sickness and found cards' charges.
 */
public final class Casting {
    private Casting() {}

    // ------------------------------------------------------------------ dual-cast (Skyrim)

    /** A dual-cast's terms: one circle higher (an Iron's level or an Empowered) for twice the Resonance. */
    public record Dual(int extraCircle, int costMultiplier) {}

    public static final Dual DUAL = new Dual(1, 2);

    /** Whether two hands' cards dual-cast: both have words, and every word in both is one shared school. */
    public static Optional<Dual> dual(Set<School> main, Set<School> off) {
        if (main.size() != 1 || !main.equals(off)) return Optional.empty();
        return Optional.of(DUAL);
    }

    // ------------------------------------------------------------------ fallen stars and the mana flask (Terraria)

    /** The chance per player per minute a fallen star lands near them: only on a clear night, under open sky. */
    public static double starChancePerMinute(boolean clear, boolean night, boolean openSky) {
        return clear && night && openSky ? 0.15 : 0.0;
    }

    /** Resonance one fallen star puts back in the bar. */
    public static final int STAR_REFILL = 40;

    /** Fallen stars it takes to brew one mana flask. */
    public static final int STARS_PER_FLASK = 3;

    /** Mana sickness after a mana flask: spells do this share of their damage, for this many ticks. */
    public static final float SICK_DAMAGE = 0.75f;
    public static final int SICK_TICKS = 200;

    /** A spell's damage, given whether the caster is mana-sick. */
    public static float sickDamage(float damage, boolean sick) {
        return sick ? damage * SICK_DAMAGE : damage;
    }

    // ------------------------------------------------------------------ found cards' charges (Noita)

    /** A found card's charges: how many casts are left of how many. A card written from known words has none. */
    public record Charges(int left, int max) {
        public Charges {
            if (max < 1 || left < 0 || left > max) throw new IllegalArgumentException("bad charges");
        }

        public boolean spent() { return left == 0; }

        public Charges use() {
            if (spent()) throw new IllegalStateException("no charges left");
            return new Charges(left - 1, max);
        }

        public Charges refilled() { return new Charges(max, max); }
    }

    /** The charges a found card comes with: fewer for bigger spells (10 at circle 1, 2 at circle 9). */
    public static Charges foundCharges(int circle) {
        int max = Math.max(2, 11 - Circles.clamp(circle));
        return new Charges(max, max);
    }

    /** Liquid Resonance (mB) to refill a found card: 25 mB per missing charge per circle. */
    public static int refillCost(Charges c, int circle) {
        return (c.max() - c.left()) * Circles.clamp(circle) * 25;
    }
}

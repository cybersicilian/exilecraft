package com.cybersicilian.exile.rules.body;

import com.cybersicilian.exile.rules.Attribute;
import java.util.Arrays;

/**
 * Health of the six parts (Design tab: The body). Each part's maximum is its base plus Vitality's +1 per pick
 * ({@link Attribute#VITALITY}). A part at zero is broken; the torso at zero is death.
 */
public final class BodyHealth {
    private static final BodyPart[] PARTS = BodyPart.values();

    private final double[] current = new double[PARTS.length];
    private final int[] max = new int[PARTS.length];

    /** A healthy body for a character with {@code vitalityPicks} Vitality picks. */
    public static BodyHealth full(int vitalityPicks, BodyConfig cfg) {
        BodyHealth b = new BodyHealth();
        for (BodyPart p : PARTS) {
            b.max[p.ordinal()] = maxHealth(p, vitalityPicks, cfg);
            b.current[p.ordinal()] = b.max[p.ordinal()];
        }
        return b;
    }

    /** Base health of a part plus what the Vitality raises are worth (+1 each, less as they stack: {@link Attribute#worth}). */
    public static int maxHealth(BodyPart part, int vitalityPicks, BodyConfig cfg) {
        int base = switch (part.kind) {
            case HEAD -> cfg.headHealth();
            case TORSO -> cfg.torsoHealth();
            case ARM -> cfg.armHealth();
            case LEG -> cfg.legHealth();
        };
        return base + Attribute.points(vitalityPicks, Attribute.VITALITY.limbHealth);
    }

    public double health(BodyPart p) { return current[p.ordinal()]; }

    public int max(BodyPart p) { return max[p.ordinal()]; }

    /** Health as a share of the maximum, 0 to 1. */
    public double fraction(BodyPart p) {
        int m = max(p);
        return m <= 0 ? 0 : Math.max(0, Math.min(1, health(p) / m));
    }

    /** How hurt the part is, 0 (whole) to 1 (broken). */
    public double injury(BodyPart p) { return 1 - fraction(p); }

    public boolean broken(BodyPart p) { return health(p) <= 0; }

    public boolean dead() { return broken(BodyPart.TORSO); }

    /** Sets a part's health directly (used when reading another mod's model); clamps to the maximum. */
    public BodyHealth set(BodyPart p, double health, int maxHealth) {
        max[p.ordinal()] = Math.max(1, maxHealth);
        current[p.ordinal()] = clamp(health, max[p.ordinal()]);
        return this;
    }

    /** Changes the maximum (a Vitality pick); keeps the same missing health. */
    public void setMax(BodyPart p, int maxHealth) {
        double missing = max(p) - health(p);
        max[p.ordinal()] = Math.max(1, maxHealth);
        current[p.ordinal()] = clamp(max[p.ordinal()] - missing, max[p.ordinal()]);
    }

    /** Takes {@code amount} from the part; returns what was actually taken. */
    public double damage(BodyPart p, double amount) {
        double before = health(p);
        current[p.ordinal()] = clamp(before - Math.max(0, amount), max(p));
        return before - health(p);
    }

    /** Heals the part by {@code amount}; returns what was actually healed. */
    public double heal(BodyPart p, double amount) {
        double before = health(p);
        current[p.ordinal()] = clamp(before + Math.max(0, amount), max(p));
        return health(p) - before;
    }

    public BodyHealth copy() {
        BodyHealth b = new BodyHealth();
        System.arraycopy(current, 0, b.current, 0, current.length);
        System.arraycopy(max, 0, b.max, 0, max.length);
        return b;
    }

    private static double clamp(double v, int max) { return Math.max(0, Math.min(max, v)); }

    @Override
    public String toString() { return "BodyHealth" + Arrays.toString(current) + "/" + Arrays.toString(max); }
}

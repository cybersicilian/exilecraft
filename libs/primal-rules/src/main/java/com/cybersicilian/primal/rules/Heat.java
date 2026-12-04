package com.cybersicilian.primal.rules;

/**
 * Heat in items and fires, in degrees Celsius. An item's heat is stored as the temperature it had at a moment (a game
 * tick) and read by Newton's cooling from there, so a hot ingot in a chest cools without anything ticking it.
 *
 * <p>The glow bands are the colours a smith reads heat by; the temper bands are the oxide colours a hardened steel
 * shows when it is reheated gently after quenching.
 */
public final class Heat {
    /** The air, and everything left long enough. */
    public static final double AMBIENT = 20;
    /** How fast a hot item cools in the open, per tick (about half its heat above the air in 30 seconds). */
    public static final double AIR_RATE = 0.00115;
    /** How fast metal on an anvil cools, per tick: the anvil draws heat away (about half in 12 seconds). */
    public static final double ANVIL_RATE = 0.0029;
    /** How fast an item on a fire approaches the fire's heat, per tick (about half the gap in 8 seconds). */
    public static final double FIRE_RATE = 0.0043;
    /** Below this an item counts as cold and loses its heat data. */
    public static final double COLD = 40;
    /** Bare hands can't hold anything hotter. */
    public static final double SCALDING = 120;

    private Heat() {
    }

    /** The temperature {@code ticks} after it was {@code t0}, cooling toward {@code toward} at {@code rate}. */
    public static double approach(double t0, double toward, long ticks, double rate) {
        if (ticks <= 0) {
            return t0;
        }
        return toward + (t0 - toward) * Math.exp(-rate * ticks);
    }

    /** Cooling in the open air. */
    public static double cooled(double t0, long ticks) {
        return approach(t0, AMBIENT, ticks, AIR_RATE);
    }

    /** The colour hot metal glows. */
    public enum Glow {
        NONE(0, 0x00000000),
        FAINT(480, 0x40701008),
        DARK_RED(600, 0x80A01810),
        CHERRY(750, 0xB0E02818),
        ORANGE(900, 0xC8FF6A10),
        YELLOW(1050, 0xD8FFC030),
        WHITE(1200, 0xE8FFF0D0);

        /** The lowest temperature of the band. */
        public final int from;
        /** ARGB tint drawn over the item: the alpha is how strongly it shows. */
        public final int argb;

        Glow(int from, int argb) {
            this.from = from;
            this.argb = argb;
        }
    }

    public static Glow glow(double t) {
        Glow out = Glow.NONE;
        for (Glow g : Glow.values()) {
            if (t >= g.from) {
                out = g;
            }
        }
        return out;
    }

    /**
     * The oxide colour a hardened piece takes from the hottest it reached since it was quenched. {@link #NONE} below
     * straw; {@link #SPOILED} above blue, where the hardness is drawn out again.
     */
    public enum Temper {
        NONE(0, 0x00000000),
        STRAW(200, 0x90E8C878),
        BRONZE(240, 0x90B07838),
        PURPLE(270, 0x9070388C),
        BLUE(295, 0x903858B8),
        SPOILED(340, 0x00000000);

        public final int from;
        public final int argb;

        Temper(int from, int argb) {
            this.from = from;
            this.argb = argb;
        }
    }

    public static Temper temper(double peak) {
        Temper out = Temper.NONE;
        for (Temper t : Temper.values()) {
            if (peak >= t.from) {
                out = t;
            }
        }
        return out;
    }
}

package com.cybersicilian.exile.rules;

/**
 * The Act 0 camp stations' weather rules (Flora, fauna and food tab: campfire tier, "Campfire, drying rack, quern,
 * salt pan"; Materials tab: salt by evaporating seawater, salt pans as the evaporation tower's hand tier).
 *
 * <p>A drying rack dries at a rate: 1.0 is the recipe's own time, in shade on a still day. Sun, wind, smoke from a
 * fire below and a hot climate speed it up; rain on an open rack nearly stops it, and damp air under a roof slows it.
 * A salt pan loses a quarter of its water per successful evaporation roll; the chance per roll comes from the same
 * weather, and a fire under the pan boils it whatever the sky does. A full pan of seawater leaves salt; fresh water
 * leaves only a trace.
 *
 * <p>Fire (Design tab, By hand: lighting is a verb): a campfire is placed unlit and lit with a bow drill, whose chance
 * grows with Cooking; the drill lights whatever flint and steel would, at that chance. Rain or snow on an uncovered
 * fire puts it out.
 */
public final class CampRules {
    private CampRules() {}

    /** What the sky and the camp around a station are doing. */
    public record Weather(boolean skyOpen, boolean day, boolean raining, int openSides, boolean fireBelow,
                          double temperature) {
        public Weather {
            openSides = Math.max(0, Math.min(4, openSides));
        }
    }

    /** Slowest and fastest a rack ever dries, as a multiple of the recipe's time. */
    public static final double MIN_RATE = 0.1;
    public static final double MAX_RATE = 3.0;
    /** Rain falling on an open rack. */
    public static final double RAIN_ON_RACK = 0.2;
    /** Rain about, rack under a roof: damp air. */
    public static final double DAMP_AIR = 0.75;
    /** Direct sun on an open rack in daylight. */
    public static final double SUN = 1.5;
    /** Each open side adds this much (four open sides: a breezy rack). */
    public static final double WIND_PER_SIDE = 0.125;
    /** Smoke from a lit fire under the rack. */
    public static final double SMOKE = 1.5;
    /** Biome temperature above which it is hot, and below which it is cold (vanilla scale: plains 0.8, desert 2.0). */
    public static final double HOT = 1.0;
    public static final double COLD = 0.3;
    public static final double HOT_FACTOR = 1.25;
    public static final double COLD_FACTOR = 0.75;

    /** How fast a drying rack dries, as a multiple of the recipe's time (1.0: as written). */
    public static double dryingRate(Weather w) {
        double rate;
        if (w.raining() && w.skyOpen()) {
            rate = RAIN_ON_RACK;
        } else {
            rate = w.raining() ? DAMP_AIR : 1.0;
            if (w.skyOpen() && w.day() && !w.raining()) rate *= SUN;
        }
        rate *= 1.0 + WIND_PER_SIDE * w.openSides();
        if (w.fireBelow()) rate *= SMOKE;
        rate *= climate(w.temperature());
        return clamp(rate, MIN_RATE, MAX_RATE);
    }

    /** Water quarters a full salt pan holds. */
    public static final int PAN_WATER = 3;
    /** Salt left by one full pan of seawater. */
    public static final int SEAWATER_SALT = 2;
    /** Chance that a full pan of fresh water leaves one salt (a trace of minerals). */
    public static final double FRESH_SALT_CHANCE = 0.1;
    /** Most salt a pan can hold before someone scrapes it out. */
    public static final int PAN_SALT_MAX = 6;
    /** Chance a random tick takes a quarter of the water, in full sun on a still mild day. */
    public static final double PAN_SUN_CHANCE = 0.2;
    /** In shade or at night the water still goes, slowly. */
    public static final double PAN_SHADE_CHANCE = 0.03;
    /** A fire under the pan boils it. */
    public static final double PAN_BOIL_CHANCE = 0.5;

    /**
     * The chance a random tick evaporates one quarter of a pan's water. A vanilla random tick reaches a block about
     * once a minute, so a full pan in sun takes about a day; boiled, a few minutes. Rain on an open pan stops it.
     */
    public static double evaporationChance(Weather w) {
        if (w.fireBelow()) return PAN_BOIL_CHANCE;
        if (w.raining() && w.skyOpen()) return 0.0;
        double chance = w.skyOpen() && w.day() && !w.raining() ? PAN_SUN_CHANCE : PAN_SHADE_CHANCE;
        chance *= 1.0 + WIND_PER_SIDE * w.openSides();
        chance *= climate(w.temperature());
        return clamp(chance, 0.0, 1.0);
    }

    /**
     * Salt left when the last quarter of a pan's water goes. {@code roll} is a uniform random number in [0, 1):
     * seawater always leaves {@link #SEAWATER_SALT}; fresh water leaves one salt on a lucky roll.
     */
    public static int saltPerPan(boolean seawater, double roll) {
        if (seawater) return SEAWATER_SALT;
        return roll < FRESH_SALT_CHANCE ? 1 : 0;
    }

    /** Salt a pan holds after a pan's worth is added, capped at {@link #PAN_SALT_MAX}. */
    public static int addSalt(int held, int added) {
        return Math.max(0, Math.min(PAN_SALT_MAX, held + added));
    }

    /** Ticks between rain checks on a lit campfire (two seconds). */
    public static final int FIRE_CHECK_TICKS = 40;
    /** Chance per check that rain or snow on an open campfire puts it out (about eight seconds on average). */
    public static final double FIRE_DOUSE_CHANCE = 0.25;

    /** True when this check puts the fire out: it must be uncovered under falling rain or snow. */
    public static boolean dousesFire(boolean skyOpen, boolean raining, double roll) {
        return skyOpen && raining && roll < FIRE_DOUSE_CHANCE;
    }

    /** A bow drill's chance to light tinder at Cooking level 1, and the most practice can make it. */
    public static final double BOW_DRILL_BASE = 0.35;
    public static final double BOW_DRILL_PER_LEVEL = 0.01;
    public static final double BOW_DRILL_MAX = 0.95;
    /** Damp tinder (rain about, even under cover) lights half as often; open rain never. */
    public static final double DAMP_TINDER = 0.5;

    /** The chance one full draw of a bow drill catches (a campfire, a candle, or fire on a face). */
    public static double bowDrillChance(int cookingLevel, boolean raining, boolean skyOpen) {
        if (raining && skyOpen) return 0.0;
        double chance = Math.min(BOW_DRILL_MAX, BOW_DRILL_BASE + BOW_DRILL_PER_LEVEL * Math.max(0, cookingLevel - 1));
        return raining ? chance * DAMP_TINDER : chance;
    }

    static double climate(double temperature) {
        if (temperature > HOT) return HOT_FACTOR;
        if (temperature < COLD) return COLD_FACTOR;
        return 1.0;
    }

    private static double clamp(double v, double lo, double hi) { return Math.max(lo, Math.min(hi, v)); }
}

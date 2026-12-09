package com.cybersicilian.exile.rules;

/**
 * Fuel is energy, not recipes (Ian, 2026-11-29: "I don't want you to use specific fuel combos in things like the pit
 * kiln; it should have a certain energy threshold"). Every fuelled thing in the pack keeps one number, its stored
 * energy, and anything that burns adds to it.
 *
 * <p>The unit is the <b>burn tick</b>: one tick of a vanilla furnace. An item's energy is its vanilla/NeoForge burn
 * time (a stick 100, a log 300, charcoal or coal 1600) times a data-driven factor (1.0 by default), unless the fuel
 * table names it outright (dry grass and fibre have no furnace burn time but are good kindling).
 *
 * <ul>
 *   <li>Pit kiln: holds energy up to what the firing needs (the slowest piece's {@code energy}, or the default);
 *       it needs at least one piece of kindling to catch. Its look moves through four fill stages by the fraction.</li>
 *   <li>Campfire: a lit fire burns one unit every {@code ticksPerUnit} ticks; the first light gives a small store
 *       (about two minutes), fuel tops it up to a cap, and at zero it goes out.</li>
 * </ul>
 */
public final class FireRules {
    private FireRules() {}

    /** Defaults, used when the data table is missing a value. */
    public static final double ENERGY_PER_BURN_TICK = 1.0;
    public static final int KINDLING_ENERGY = 50;
    /** What a firing needs when its row does not say: four sticks and four logs, as the old recipe asked. */
    public static final int KILN_DEFAULT_ENERGY = 1600;
    public static final int KILN_MIN_KINDLING = 1;
    /** A campfire burns one unit every five ticks: a stick 25 s, a log 75 s, charcoal about 6.7 min. */
    public static final int CAMPFIRE_TICKS_PER_UNIT = 5;
    /** The tinder and the drill's ember: about two minutes. */
    public static final int CAMPFIRE_LIGHT_ENERGY = 480;
    /** A campfire holds at most this much (half an hour of burn): space on the hearth is finite. */
    public static final int CAMPFIRE_MAX_ENERGY = 7200;
    /** Fill stages shown in the world: 0 empty, 1 and 2 filling, 3 ready or full. */
    public static final int STAGES = 4;

    /** Energy from an item's burn time, rounded down, never negative. */
    public static int energy(int burnTicks, double perBurnTick) {
        if (burnTicks <= 0 || perBurnTick <= 0) return 0;
        return (int) Math.min(Integer.MAX_VALUE, Math.floor(burnTicks * perBurnTick));
    }

    /** Share of {@code need} stored, 0 to 1. */
    public static double fraction(int energy, int need) {
        if (need <= 0) return energy > 0 ? 1.0 : 0.0;
        return Math.max(0.0, Math.min(1.0, energy / (double) need));
    }

    /** Whole percent of {@code need} stored (for the action bar), 0 to 100. */
    public static int percent(int energy, int need) {
        return (int) Math.floor(fraction(energy, need) * 100.0 + 1e-9);
    }

    /** A pit kiln is ready to light once it has the energy the firing needs and enough kindling to catch. */
    public static boolean kilnReady(int energy, int need, int kindling, int minKindling) {
        return energy >= need && kindling >= Math.max(1, minKindling);
    }

    /**
     * How many pieces a kiln's next fuel load wants, so a hauler brings them in one trip (#2818): with the energy met,
     * the kindling it still lacks; else enough fuel worth {@code unitEnergy} a piece to meet {@code need}. At least 1.
     */
    public static int kilnLoad(int energy, int need, int kindling, int minKindling, int unitEnergy) {
        if (energy >= need) return Math.max(1, Math.max(1, minKindling) - kindling);
        if (unitEnergy <= 0) return 1;
        return Math.max(1, (int) (((long) need - energy + unitEnergy - 1) / unitEnergy));
    }

    /**
     * The pit kiln's fill stage: 0 nothing in yet, 1 under half, 2 half or more (or full without kindling), 3 ready.
     * The four stages map onto the kiln's existing models (pieces, grass, sticks, fuelled).
     */
    public static int kilnStage(int energy, int need, int kindling, int minKindling) {
        if (energy <= 0 && kindling <= 0) return 0;
        if (kilnReady(energy, need, kindling, minKindling)) return 3;
        return fraction(energy, need) < 0.5 ? 1 : 2;
    }

    /** A store takes more fuel while it is under its cap (the last piece may overshoot; the excess is lost). */
    public static boolean accepts(int stored, int offered, int cap) {
        return offered > 0 && stored < cap;
    }

    /** The store after adding {@code offered}, clamped to the cap. */
    public static int add(int stored, int offered, int cap) {
        return (int) Math.min((long) cap, Math.max(0L, (long) stored + Math.max(0, offered)));
    }

    /** Campfire flame bands, by energy left: under 30 s dying, under 2.5 min low, under 10 min steady. */
    public static final int BAND_LOW = 120, BAND_STEADY = 600, BAND_ROARING = 2400;

    /** A campfire's fuel band for its flames: 0 dying, 1 low (a fresh light), 2 steady, 3 roaring. */
    public static int campfireBand(int energy) {
        if (energy < BAND_LOW) return 0;
        if (energy < BAND_STEADY) return 1;
        if (energy < BAND_ROARING) return 2;
        return 3;
    }

    /**
     * The campfire's look, one of seven stages (Ian, 2026-11-29: "campfires should have visual cues of burn state").
     * Stored on the block as the {@code burn} property. Unlit: laid (fresh logs, never burned), out (charred logs on
     * ash, burned down or kicked out), doused (soaked, steaming logs: rain or water). Lit, by energy left: dying,
     * low embers, steady, roaring. These are display thresholds only; they don't change how fuel burns.
     */
    public static final int STAGE_LAID = 0, STAGE_OUT = 1, STAGE_DOUSED = 2,
            STAGE_DYING = 3, STAGE_LOW = 4, STAGE_STEADY = 5, STAGE_ROARING = 6;
    public static final int STAGE_MAX = STAGE_ROARING;
    /** Lit stage thresholds, in energy: low from 15 s left, steady from 50 s, roaring from 100 s (a fresh light). */
    public static final int STAGE_LOW_AT = 60, STAGE_STEADY_AT = 200, STAGE_ROARING_AT = 400;

    /** A lit fire's stage by its store: under 15 s dying, under 50 s low embers, under 100 s steady, else roaring. */
    public static int litStage(int energy) {
        if (energy < STAGE_LOW_AT) return STAGE_DYING;
        if (energy < STAGE_STEADY_AT) return STAGE_LOW;
        if (energy < STAGE_ROARING_AT) return STAGE_STEADY;
        return STAGE_ROARING;
    }

    public static boolean isLitStage(int stage) {
        return stage >= STAGE_DYING && stage <= STAGE_ROARING;
    }

    /**
     * An unlit fire's stage, from the one it had: a lit stage means the fire was just put out some other way (a
     * shovel, water), so it is doused when it sits in water and out otherwise; unlit stages stay as they are.
     */
    public static int unlitStage(int current, boolean inWater) {
        if (!isLitStage(current)) return Math.max(STAGE_LAID, Math.min(STAGE_DOUSED, current));
        return inWater ? STAGE_DOUSED : STAGE_OUT;
    }

    /** Light by stage: roaring 15, steady 13, low 10, dying 6; unlit 0. */
    public static int stageLight(int stage) {
        return switch (stage) {
            case STAGE_ROARING -> 15;
            case STAGE_STEADY -> 13;
            case STAGE_LOW -> 10;
            case STAGE_DYING -> 6;
            default -> 0;
        };
    }

    /** Whole seconds a campfire with this store keeps burning. */
    public static int secondsLeft(int energy, int ticksPerUnit) {
        if (energy <= 0) return 0;
        return (int) ((long) energy * Math.max(1, ticksPerUnit) / 20L);
    }
}

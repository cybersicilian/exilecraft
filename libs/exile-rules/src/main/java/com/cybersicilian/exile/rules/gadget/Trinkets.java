package com.cybersicilian.exile.rules.gadget;

import java.util.List;

/**
 * The sixteen worn pieces taken from other games (docs/accessories-catalogue.md, #3599; Ian, 2026-12-18: "build
 * everything"): each is one verb the pack had no accessory for, worn in the accessory pool. Here are the pieces and
 * the arithmetic of each verb; the game's side is Exile Core's {@code trinket} package.
 */
public final class Trinkets {
    public enum Verb { STOMP, COIL, BLAST, FALLS, AIR_STEP, WEB, PITCH, AEGIS, BLOOD, MEND, MOURN, LIGHT, FLANK, HEARTH, SCENT, LISTEN }

    /** A piece: its item id, the act it is made in, its verb. */
    public record Piece(String id, int act, Verb verb) {}

    public static final List<Piece> ALL = List.of(
            new Piece("hearth_pebble", 1, Verb.HEARTH),
            new Piece("pitchers_mitt", 1, Verb.PITCH),
            new Piece("hobnail_stompers", 2, Verb.STOMP),
            new Piece("dancers_charm", 2, Verb.LIGHT),
            new Piece("trackers_nosegay", 2, Verb.SCENT),
            new Piece("fallclimbers_fins", 3, Verb.FALLS),
            new Piece("flank_bracer", 3, Verb.FLANK),
            new Piece("menders_cap", 3, Verb.MEND),
            new Piece("listeners_earring", 3, Verb.LISTEN),
            new Piece("coil_spring_greaves", 4, Verb.COIL),
            new Piece("spinneret_belt", 4, Verb.WEB),
            new Piece("blast_boots", 5, Verb.BLAST),
            new Piece("aegis_phylactery", 5, Verb.AEGIS),
            new Piece("bloodletters_cuff", 5, Verb.BLOOD),
            new Piece("stride_air_soles", 6, Verb.AIR_STEP),
            new Piece("mourners_mask", 6, Verb.MOURN));

    private Trinkets() {}

    public static Piece of(Verb verb) {
        for (Piece p : ALL) if (p.verb() == verb) return p;
        throw new IllegalArgumentException(verb.name());
    }

    // --- Hobnail Stompers: land on a foe and it takes your fall ---

    /** The least fall, in blocks, that stomps. */
    public static final float STOMP_MIN = 1.5f;

    /** What a foe landed on takes from a fall of {@code distance} blocks: nothing under {@link #STOMP_MIN}. */
    public static float stomp(float distance) {
        return distance < STOMP_MIN ? 0 : (float) Math.ceil(distance) + 1;
    }

    // --- Coil-Spring Greaves: hold sneak to coil, let go to leap ---

    /** Ticks of sneaking before the springs count as coiled, and the ticks at which they are wound full. */
    public static final int COIL_MIN = 6, COIL_FULL = 30;
    /** A plain jump's upward speed, and what a full coil adds to it. */
    public static final double JUMP = 0.42, COIL_MOST = 0.62;

    /** How wound the springs are after {@code held} ticks of sneaking: 0 (not coiled) to 1. */
    public static double coiled(int held) {
        return held < COIL_MIN ? 0 : Math.min(1, held / (double) COIL_FULL);
    }

    /** The upward speed of the leap; 0 when the springs weren't coiled. */
    public static double leap(int held) {
        double c = coiled(held);
        return c == 0 ? 0 : JUMP + COIL_MOST * c;
    }

    /** How high the leap carries, in blocks: the fall the greaves take on themselves when it lands. */
    public static double leapHeight(int held) {
        double v = leap(held), y = 0;
        while (v > 0) {
            y += v;
            v = (v - 0.08) * 0.98;
        }
        return y;
    }

    /** The stamina the leap takes. */
    public static float leapCost(int held) { return (float) (10 + 15 * coiled(held)); }

    // --- Fallclimber's Fins: swim up falling water ---

    /** Blocks a tick the fins climb a fall. */
    public static final double FALLS_RISE = 0.3;

    // --- Stride-Air Soles: walk on air a moment off a ledge ---

    /** Ticks of air the soles give: a second and a half. */
    public static final int AIR_STEP_TICKS = 30;

    /** Whether the soles still hold after {@code ticks} off the ledge; a jump, or sneaking, ends the stride. */
    public static boolean strides(int ticks, boolean walkedOff, boolean sneak) {
        return walkedOff && !sneak && ticks <= AIR_STEP_TICKS;
    }

    // --- Spinneret Belt: sneak in the air to spin a web floor ---

    public static final int WEB_TICKS = 400, WEB_COOLDOWN = 40, WEB_RADIUS = 1;
    public static final float WEB_COST = 25;

    // --- Pitcher's Mitt: what you throw flies flat and far ---

    /** A thrown thing's speed, times this: about half again the reach, on a flatter line. */
    public static final double PITCH_SPEED = 1.25;

    // --- Aegis Phylactery: a blow drains mana before health ---

    /** Mana a point of harm costs. */
    public static final float AEGIS_PRICE = 3;

    /** A blow split between the two bars. */
    public record Split(float health, float mana) {}

    /** How a blow of {@code damage} falls on a wearer with {@code mana} in the bar: mana pays first. */
    public static Split aegis(float damage, float mana) {
        if (damage <= 0 || mana <= 0) return new Split(Math.max(0, damage), 0);
        float covered = Math.min(damage, mana / AEGIS_PRICE);
        return new Split(damage - covered, covered * AEGIS_PRICE);
    }

    // --- Bloodletter's Cuff: out of mana, a spell is paid for in health ---

    /** The share of the bar at or under which the cuff bleeds, the health a bleed takes, the share of the bar it gives. */
    public static final float BLOOD_AT = 0.1f, BLOOD_PRICE = 2, BLOOD_GIVES = 0.25f;

    /** Whether the cuff bleeds now: the bar is all but empty and the wearer can spare the blood. */
    public static boolean bleeds(float mana, float maxMana, float health) {
        return maxMana > 0 && mana <= maxMana * BLOOD_AT && health > BLOOD_PRICE * 2;
    }

    // --- Mender's Cap: stand still and you and allies near you mend ---

    public static final int MEND_STILL = 40, MEND_EVERY = 20;
    public static final float MEND_AMOUNT = 1;
    public static final double MEND_RANGE = 4;

    /** Whether the cap mends on this tick, {@code still} ticks after its wearer last moved. */
    public static boolean mends(int still) {
        return still >= MEND_STILL && (still - MEND_STILL) % MEND_EVERY == 0;
    }

    // --- Mourner's Mask: a foe you kill rises to fight for you ---

    public static final int MOURN_TICKS = 400;
    /** The most health a foe may have had and still rise: the mask raises soldiers, not champions. */
    public static final float MOURN_MOST_HEALTH = 60;

    // --- Dancer's Charm: the less you carry, the faster you swing ---

    /** The swing speed an empty bag gives, as a share added. */
    public static final double LIGHT_MOST = 0.25;

    /** The share of swing speed added with {@code empty} of the bag's {@code slots} bare. */
    public static double light(int empty, int slots) {
        return slots <= 0 ? 0 : LIGHT_MOST * Math.max(0, Math.min(empty, slots)) / slots;
    }

    // --- Flank Bracer: blows from the front harm less, from behind more ---

    public static final float FLANK_FRONT = 0.75f, FLANK_BACK = 1.25f;
    /** How far to the fore or the rear (the cosine against the wearer's facing) a blow must come from to count. */
    public static final double FLANK_ARC = 0.5;

    /** A blow's harm, by {@code facing}: the cosine between where the wearer looks and where the blow came from. */
    public static float flank(float damage, double facing) {
        return facing >= FLANK_ARC ? damage * FLANK_FRONT : facing <= -FLANK_ARC ? damage * FLANK_BACK : damage;
    }

    // --- Hearth Pebble: a stone that holds what it sat by ---

    /** Seconds the pebble stays warm or cold. */
    public static final int HEARTH_SECONDS = 300;

    /** The pebble a second on: positive seconds of warmth left, negative of cold. Fire wins over snow. */
    public static int hearth(int held, boolean byFire, boolean inSnow) {
        if (byFire) return HEARTH_SECONDS;
        if (inSnow) return -HEARTH_SECONDS;
        return held > 0 ? held - 1 : held < 0 ? held + 1 : 0;
    }

    // --- Tracker's Nosegay: fresh tracks show ---

    /** How far the nose reaches, how many steps of a trail it keeps, and the ticks between steps. */
    public static final int SCENT_RANGE = 24, SCENT_STEPS = 8, SCENT_EVERY = 20;

    // --- Listener's Earring: speech in a tongue you don't know reads half clear ---

    public static final double LISTEN_SHARE = 0.5;

    /** The share of a tongue's words the wearer follows, knowing {@code known} of them unaided. */
    public static double listen(double known) { return Math.max(known, LISTEN_SHARE); }
}

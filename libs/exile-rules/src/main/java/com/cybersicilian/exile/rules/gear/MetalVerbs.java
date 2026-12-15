package com.cybersicilian.exile.rules.gear;

/**
 * The rules of the six mod metals' Tinkers traits (#3511; Ian, 2026-12-14: "they all get tinkers materials"): one
 * verb a metal, each the gear end of the job the metal has in machines (docs/progression/material-roles.md). Pure
 * numbers and tests here; Exile Tinkers' {@code modifier/metal} classes are the game side.
 *
 * <ul>
 *   <li>Nickel, Disarming (magnets): a full hit pulls the weapon out of the struck foe's hand for a while.</li>
 *   <li>Sky steel, Holdover (the cell that holds more than it should): what a killing blow did not need is held.</li>
 *   <li>Energite, Dynamo (power cores): work done with the tool charges what the wielder carries.</li>
 *   <li>Titanium, Ablative (what takes rocket exhaust): the plate takes fire and blast, not the wearer.</li>
 *   <li>Iridium, Containment (what contains stellar matter): a struck foe cannot teleport, burst or split.</li>
 * </ul>
 * Prometheum's Entangled (non-locality) has no arithmetic: a drop is either sent to the linked container or not.
 * Disarming and Containment are a duration each, read with {@link #holds}.
 */
public final class MetalVerbs {
    private MetalVerbs() {
    }

    // --- Nickel: Disarming ---------------------------------------------------------------------------------

    /** How long a disarmed foe's weapon stays out of its hand, in ticks. */
    public static final int DISARM_TICKS = 100;

    // --- Sky steel: Holdover ----------------------------------------------------------------------------------

    /** How long the blade holds what a kill did not need, in ticks. */
    public static final int HOLD_TICKS = 200;

    /**
     * What a blow of {@code damage} leaves over on a foe with {@code health} left: nothing unless it kills, and never
     * more than the foe's whole health (a blade holds no more than the foe held).
     */
    public static float heldOver(float damage, float health, float maxHealth) {
        if (!(damage > health) || !(health > 0.0F)) return 0.0F;
        return Math.max(0.0F, Math.min(damage - health, maxHealth));
    }

    /** Whether something set to last until tick {@code until} still holds at tick {@code now}. */
    public static boolean holds(long now, long until) {
        return until > now;
    }

    // --- Energite: Dynamo -------------------------------------------------------------------------------------

    /** Charge for a point of block hardness broken, and for a point of damage dealt. */
    public static final int CHARGE_PER_HARDNESS = 40;
    public static final int CHARGE_PER_DAMAGE = 20;
    /** The least a piece of work gives, and the most. */
    public static final int CHARGE_MIN = 10;
    public static final int CHARGE_MAX = 400;

    /** The charge breaking a block of {@code hardness} makes. A block broken at a touch (hardness 0) makes none. */
    public static int chargeForBlock(float hardness) {
        if (!(hardness > 0.0F)) return 0;
        return clampCharge(Math.round(hardness * CHARGE_PER_HARDNESS));
    }

    /** The charge a blow that dealt {@code damage} makes. A blow that dealt nothing makes none. */
    public static int chargeForBlow(float damage) {
        if (!(damage > 0.0F)) return 0;
        return clampCharge(Math.round(damage * CHARGE_PER_DAMAGE));
    }

    private static int clampCharge(int charge) {
        return Math.max(CHARGE_MIN, Math.min(CHARGE_MAX, charge));
    }

    // --- Titanium: Ablative -----------------------------------------------------------------------------------

    /** Pieces that take the whole of a burn or a blast between them: a full suit. */
    public static final int FULL_SUIT = 4;
    /** Durability a plate pays for each point of damage it takes for the wearer. */
    public static final int WEAR_PER_POINT = 2;

    /** The part of {@code damage} that {@code pieces} sound Ablative plates take: a quarter each. */
    public static float ablated(float damage, int pieces) {
        if (!(damage > 0.0F) || pieces <= 0) return 0.0F;
        return damage * Math.min(pieces, FULL_SUIT) / FULL_SUIT;
    }

    /** The durability one plate pays for its quarter of {@code damage}: at least a point. */
    public static int ablativeWear(float damage) {
        if (!(damage > 0.0F)) return 0;
        return Math.max(1, (int) Math.ceil(damage / FULL_SUIT * WEAR_PER_POINT));
    }

    // --- Iridium: Containment ---------------------------------------------------------------------------------

    /** How long a struck foe stays contained, in ticks. */
    public static final int CONTAIN_TICKS = 100;
}

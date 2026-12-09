package com.cybersicilian.exile.rules;

import java.util.Set;

/**
 * Single-kind slots (design bible: Inventory, #265): carried slots outside the bag ({@link Inventory}) that hold only
 * one kind of thing, such as an ore bag or a hod of building blocks, opened by perks so skills grow what you carry too.
 *
 * <p>A kind is data but for its name. A perk node opens slots by granting {@code kind_slot.<slot id>: n} in its skill
 * table ({@code "grants"}); the slot type and what it takes (its item tag) are the accessory mod's own data. A player
 * has as many slots of a kind as their taken perks grant toward it, up to {@link #MAX}. Since a player keeps only the
 * slot kinds Ian listed ({@link Accessories#PLAYER_SLOTS}), a new kind also adds its name to {@link #SLOTS}.
 * Picked-up items top up a slot already holding the same item ({@link Ammo#room}): an empty slot never fills itself.
 */
public final class SingleKind {
    /** The grant prefix: a node granting {@code kind_slot.ore_bag: 1} opens one {@code ore_bag} slot. */
    public static final String GRANT_PREFIX = "kind_slot.";
    /** Slots of one kind at most, whatever the data grants: one row. */
    public static final int MAX = Inventory.ROW;
    /** The kinds: the ore bag (ore and raw ore) and the hod (building blocks), by their slot type ids. */
    public static final Set<String> SLOTS = Set.of("ore_bag", "hod");

    private SingleKind() {}

    /** The grant that opens slots of slot type {@code slot}. */
    public static String grant(String slot) { return GRANT_PREFIX + slot; }

    /** Slots of a kind for perks that grant {@code granted} toward it in all. */
    public static int slots(int granted) { return Math.max(0, Math.min(MAX, granted)); }

    /** Slots the slot type must gain over its data-pack size {@code base} to reach what {@code granted} opens. */
    public static int bonus(int granted, int base) { return Math.max(0, slots(granted) - Math.max(0, base)); }
}

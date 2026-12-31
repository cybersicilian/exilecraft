package com.cybersicilian.exile.rules;

import java.util.List;
import java.util.function.Predicate;

/**
 * Dedicated ammo slots: worn slots that hold ammunition outside the 18-slot bag ({@link Inventory}), so a full pack never
 * leaves a launcher or a gun dry. There is one row per {@link Kind}: arrows and rockets for bows and crossbows, and
 * bullets for guns. Every player starts with {@link #BASE} of each; each perk in {@link #GROWTH_PERKS} opens one more of
 * each, up to {@link #MAX}. The two perks are the design's own promises of ammo carried outside the bag: Leatherworker's
 * Quivers and Outfitter's Pouches (Skills and perks tab, Tailoring).
 *
 * <p>A weapon draws from them in this order: ammo held in a hand (a deliberate pick) first, then its kind's slots in
 * order, then the bag. Picked-up ammo tops up a slot already holding the same item before it goes in the bag, so an
 * empty slot never fills itself: what goes there is the player's choice.
 */
public final class Ammo {
    /** What a row of ammo slots holds. Each kind is its own worn slot type (Curios' slot id {@link #slot()}). */
    public enum Kind {
        /** Arrows and rockets, for bows and crossbows ({@code #curios:ammo}). */
        ARROWS("ammo"),
        /** Bullets, rounds, nails and gun rockets, for guns, and the charge cells a cell-fed gun draws on
         * ({@link ChargeCell}; {@code #curios:bullets}). */
        BULLETS("bullets"),
        /** Dedicated rocket capacity. Existing ammunition rows retain their old contents. */
        ROCKETS("rockets");

        private final String slot;

        Kind(String slot) { this.slot = slot; }

        /** The slot type's id; its item tag is {@code #curios:<id>}. */
        public String slot() { return slot; }
    }

    /** Arrows' slot type id, kept for callers that only mean bows. */
    public static final String SLOT = Kind.ARROWS.slot();
    /** Slots of each kind every player has. */
    public static final int BASE = 1;
    /** Slots of each kind at most. */
    public static final int MAX = 3;
    /** Perk node ids that each open one more slot of every kind. */
    public static final List<String> GROWTH_PERKS = List.of("tailoring.quivers", "tailoring.pouches");

    private Ammo() {}

    /** Slots of each kind for a player who has the perks {@code hasPerk} accepts. */
    public static int slots(Predicate<String> hasPerk) {
        int n = BASE;
        for (String perk : GROWTH_PERKS) if (hasPerk.test(perk)) n++;
        return Math.min(MAX, n);
    }

    /** Slots the worn slot type must gain over its data-pack size {@code base} to reach {@code wanted}. */
    public static int bonus(int wanted, int base) {
        return Math.max(0, Math.min(MAX, wanted) - base);
    }

    /** How many of {@code incoming} a slot already holding {@code held} of a stack of at most {@code max} takes. */
    public static int room(int held, int max, int incoming) {
        if (held <= 0) return 0;                      // an empty ammo slot never fills itself
        return Math.max(0, Math.min(incoming, max - held));
    }

    /** How many of {@code wanted} rounds slots holding {@code held} give before the bag is asked for the rest. */
    public static int fromSlots(int held, int wanted) {
        return Math.max(0, Math.min(held, wanted));
    }
}

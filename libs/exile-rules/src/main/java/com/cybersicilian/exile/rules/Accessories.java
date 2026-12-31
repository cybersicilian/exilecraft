package com.cybersicilian.exile.rules;

import java.util.Arrays;
import java.util.Set;

/**
 * Accessory slots (design call 4 in docs/progression/DESIGN-CALLS.md): one generic pool beside the back slot, which
 * holds the one worn pack. The pool starts at {@link #POOL_START} and grows to {@link #POOL_MAX}; the inventory shows
 * every slot the pool can grow to, the ones not open yet blocked out.
 *
 * <p>A player has only the slot kinds in {@link #PLAYER_SLOTS} (Ian, 2026-11-30): whatever kinds a mod, the accessory
 * mod or its Curios layer gives players, the rest are taken off. Mobs keep theirs.
 */
public final class Accessories {
    /** Pool slots every player starts with. */
    public static final int POOL_START = 3;
    /** Pool slots at most. */
    public static final int POOL_MAX = 6;
    /**
     * Pool slots the fitted implant frame adds (#2968, DESIGN-CALLS "Implant frame slots"): two, in the generic pool,
     * never a slot kind of their own, and never past {@link #POOL_MAX}.
     */
    public static final int FRAME_POOL = 2;

    /** The pool. */
    public static final String POOL = "curio";
    /** The worn shield ({@link WornShield}). */
    public static final String SHIELD = "shield";

    /** Storage holds normal stacks. The same kinds survive the player filter and stay out of the wearable pool. */
    public static final Set<String> STORAGE_SLOTS = with(SingleKind.SLOTS,
            Arrays.stream(Ammo.Kind.values()).map(Ammo.Kind::slot).toArray(String[]::new));

    /**
     * Every slot kind a player has, by its Curios name: the pool, the back (pack or wings), Iron's spellbook (its mod
     * reads only its own slot), every ammunition row ({@link Ammo}), the shield, and the hidden slot a combined
     * accessory's parts are worn in, and the single-kind slots perks open ({@link SingleKind#SLOTS}, #265). The
     * Linked Typewriter's slot is cut with its compat mod (Ian, 2026-11-30).
     */
    public static final Set<String> PLAYER_SLOTS =
            with(STORAGE_SLOTS, POOL, "back", "spellbook", SHIELD, "fused");

    /**
     * Slot kinds whose items stay out of the pool (Ian, 2026-11-30: the pool takes "any non wing, non ammo,
     * non-shield"): the back (packs and wings), the ammunition rows, the shield, the hidden parts slot, and the
     * kinds whose mods read only their own slot (Iron's spellbook, Neo Vitae's sockets), where a
     * worn item would do nothing, and the single-kind slots (ore and blocks are no accessories). Blocking shields stay
     * out by what they do, whatever their tags.
     */
    public static final Set<String> APART = with(STORAGE_SLOTS, "back", "spellbook", SHIELD, "fused",
            "sentient_armour_socket");
    /** The pool's own names: Curios' and the Accessories Compatibility Layer's ({@code pocket}, or {@code any}). */
    public static final Set<String> POOL_NAMES = Set.of(POOL, "pocket", "any");

    private Accessories() {}

    private static Set<String> with(Set<String> more, String... names) {
        java.util.Set<String> all = new java.util.HashSet<>(more);
        java.util.Collections.addAll(all, names);
        return Set.copyOf(all);
    }

    /** Whether an item made for slot kind {@code name} (a Curios or Accessories name) goes in the pool. */
    public static boolean poolTakes(String name) {
        return !APART.contains(name);
    }

    /** Whether the slot kind {@code name} is another kind than the pool and those kept apart (one an item is made for). */
    public static boolean otherKind(String name) {
        return poolTakes(name) && !POOL_NAMES.contains(name);
    }

    /** Pool slots shown: every one the pool can grow to, or more when another source has added some. */
    public static int poolShown(int open) {
        return Math.max(POOL_MAX, open);
    }

    /**
     * The pool slots a source adds, given the slots the pool has from everything else ({@code others}: its base size
     * and the other sources' slots): what it wants, cut so the pool never grows past {@link #POOL_MAX}. A body already
     * at the most (Mantlefolk) gains nothing.
     */
    public static int poolBonus(int wanted, int others) {
        return Math.max(0, Math.min(wanted, POOL_MAX - others));
    }

    /** Whether a player keeps the slot kind {@code name} (a Curios name). */
    public static boolean playerHas(String name) {
        return PLAYER_SLOTS.contains(name);
    }
}

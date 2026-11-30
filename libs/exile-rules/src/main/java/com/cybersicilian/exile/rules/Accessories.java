package com.cybersicilian.exile.rules;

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

    /** The pool. */
    public static final String POOL = "curio";
    /** The worn shield ({@link WornShield}). */
    public static final String SHIELD = "shield";

    /**
     * Every slot kind a player has, by its Curios name: the pool, the back (pack or wings), Iron's spellbook and the
     * Linked Typewriter (their mods read only their own slot), the arrow and bullet rows ({@link Ammo}), the shield, and
     * the hidden slot a combined accessory's parts are worn in.
     */
    public static final Set<String> PLAYER_SLOTS =
            Set.of(POOL, "back", "spellbook", "linked_typewriter", "ammo", "bullets", SHIELD, "fused");

    /**
     * Slot kinds whose items stay out of the pool (Ian, 2026-11-30: the pool takes "any non wing, non ammo,
     * non-shield"): the back (packs and wings), the arrow and bullet rows, the shield, the hidden parts slot, and the
     * kinds whose mods read only their own slot (Iron's spellbook, the Linked Typewriter, Neo Vitae's sockets), where a
     * worn item would do nothing. Blocking shields stay out by what they do, whatever their tags.
     */
    public static final Set<String> APART = Set.of("back", "spellbook", "linked_typewriter", "ammo", "bullets", SHIELD,
            "fused", "sentient_armour_socket");
    /** The pool's own names: Curios' and the Accessories Compatibility Layer's ({@code pocket}, or {@code any}). */
    public static final Set<String> POOL_NAMES = Set.of(POOL, "pocket", "any");

    private Accessories() {}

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

    /** Whether a player keeps the slot kind {@code name} (a Curios name). */
    public static boolean playerHas(String name) {
        return PLAYER_SLOTS.contains(name);
    }
}

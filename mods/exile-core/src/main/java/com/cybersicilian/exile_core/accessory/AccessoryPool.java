package com.cybersicilian.exile_core.accessory;

import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Predicate;
import net.minecraft.world.entity.player.Player;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * The accessory pool (design call 4, docs/progression/DESIGN-CALLS.md; Ian, 29 Nov 2026): every accessory of every mod
 * goes in one generic pool of slots, not in per-kind slots (ring, necklace, belt...). The exceptions keep their own
 * slot: packs (a backpack, the elytra, the glider) on the back, Iron's spellbook (casting reads its own slot), and the
 * slots other mods use as machinery rather than for wearing ({@link #OWN_SLOTS}). The accessory mod decides what fits
 * ({@code compat/CuriosPool}); without one, only {@link #EXTRA} does. Both sides; no accessory mod classes here.
 */
public final class AccessoryPool {
    /** The pool's slot type. */
    public static final String POOL = "curio";
    /** The back slot: packs and wings. */
    public static final String BACK = "back";
    /** The hidden slot type where a combined accessory's parts are worn ({@code compat/CuriosFusedMirrors}). */
    public static final String FUSED = "fused";
    /**
     * Slot types that keep their own slot and never send their items to the pool: the back, Iron's spellbook, the
     * hidden parts slot, the ammo and bullet slots (arrows and rounds are carried, not worn), the worn shield
     * ({@code gear/WornShield}), and Neo Vitae's
     * sentient armour sockets (opened by its armour, not worn).
     */
    public static final Set<String> OWN_SLOTS =
            Set.of(BACK, "spellbook", FUSED, "ammo", "bullets", "shield", "sentient_armour_socket", "linked_typewriter");
    /** Items that go in the pool though no accessory mod tags them. */
    public static final TagKey<Item> EXTRA = TagKey.create(Registries.ITEM, AccessoryRegistry.id("accessories"));
    /** Items that never go in the pool, whatever their tags. */
    public static final TagKey<Item> REFUSED = TagKey.create(Registries.ITEM, AccessoryRegistry.id("not_accessories"));

    private static volatile Predicate<ItemStack> fits = stack -> stack.is(EXTRA) && !stack.is(REFUSED);
    private static volatile BiPredicate<Player, ItemStack> wearer = (player, stack) -> false;

    private AccessoryPool() {}

    /** Set once at setup by the accessory mod's compat. */
    public static void provide(Predicate<ItemStack> pool) { fits = pool; }

    /**
     * Set once at setup by the accessory mod's compat: {@code wear} moves one of the stack into a free pool slot (on
     * the server; on the client it only answers whether it would) and says whether it did.
     */
    public static void provideWear(BiPredicate<Player, ItemStack> wear) { wearer = wear; }

    /** Puts one of the stack in a free pool slot; true when it went (or, on the client, would go) there. */
    public static boolean wear(Player player, ItemStack stack) {
        return player != null && fits(stack) && wearer.test(player, stack);
    }

    /** Whether the stack can be worn in the pool. */
    public static boolean fits(ItemStack stack) {
        return !stack.isEmpty() && fits.test(stack);
    }
}

package com.cybersicilian.exile_core.accessory;

import com.cybersicilian.exile.rules.Accessories;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.BiPredicate;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.world.entity.player.Player;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * The accessory pool (design call 4, docs/progression/DESIGN-CALLS.md; Ian, 29 Nov 2026): every accessory of every mod
 * goes in one generic pool of slots, not in per-kind slots (ring, necklace, belt...). The exceptions keep their own
 * slot: packs (a backpack, the elytra, the glider) on the back, arrows and rounds, the shield, Iron's spellbook (casting
 * reads its own slot), and the slots other mods use as machinery rather than for wearing ({@link #OWN_SLOTS}). Everything
 * else any accessory mod makes goes in the pool (Ian, 2026-11-30: "any non wing, non ammo, non-shield"). The accessory mod decides what fits
 * ({@code compat/CuriosPool}); without one, only {@link #EXTRA} does. Both sides; no accessory mod classes here.
 */
public final class AccessoryPool {
    /** The pool's slot type. */
    public static final String POOL = "curio";
    /** The back slot: packs and wings. */
    public static final String BACK = "back";
    /** The hidden slot type where a combined accessory's parts are worn ({@code compat/CuriosFusedMirrors}). */
    public static final String FUSED = "fused";
    /** Slot types whose items stay out of the pool ({@link Accessories#APART}: wings and packs, ammo, shields...). */
    public static final Set<String> OWN_SLOTS = Accessories.APART;
    /** Items that go in the pool though no accessory mod tags them. */
    public static final TagKey<Item> EXTRA = TagKey.create(Registries.ITEM, AccessoryRegistry.id("accessories"));
    /** Items that never go in the pool, whatever their tags. */
    public static final TagKey<Item> REFUSED = TagKey.create(Registries.ITEM, AccessoryRegistry.id("not_accessories"));

    private static volatile Predicate<ItemStack> fits = stack -> stack.is(EXTRA) && !stack.is(REFUSED);
    private static volatile BiPredicate<Player, ItemStack> wearer = (player, stack) -> false;
    private static volatile Predicate<ItemStack> more = stack -> false;
    private static volatile BiConsumer<ServerPlayer, Boolean> opener = (player, all) -> {};
    private static volatile Function<Player, List<ItemStack>> wornIn = player -> List.of();
    private static volatile Grower grower = (player, source, slots) -> {};

    /** Grows the pool for one source of slots ({@link #grow}). */
    @FunctionalInterface
    public interface Grower {
        void grow(ServerPlayer player, String source, int slots);
    }

    private AccessoryPool() {}

    /** Set once at setup by the accessory mod's compat. */
    public static void provide(Predicate<ItemStack> pool) { fits = pool; }

    /**
     * Set once at setup by a second accessory mod's compat (Exile Compat, for Accessories): whether that mod makes the
     * stack for a slot kind the pool takes ({@link Accessories#otherKind}), such as the Aether's gloves and pendants.
     */
    public static void provideMore(Predicate<ItemStack> other) { more = other; }

    /** Whether a second accessory mod makes the stack for a kind the pool takes. */
    public static boolean madeForMore(ItemStack stack) { return more.test(stack); }

    /**
     * Set once at setup by the accessory mod's compat: {@code wear} moves one of the stack into a free pool slot (on
     * the server; on the client it only answers whether it would) and says whether it did.
     */
    public static void provideWear(BiPredicate<Player, ItemStack> wear) { wearer = wear; }

    /** Set once at setup by the accessory mod's compat: opens every slot the pool can grow to, or closes them again. */
    public static void provideOpen(BiConsumer<ServerPlayer, Boolean> open) { opener = open; }

    /**
     * Set once at setup by the accessory mod's compat: the stacks worn in the player's pool slots, the live stacks (a
     * change made to one stays in its slot), empty slots left out.
     */
    public static void provideWorn(Function<Player, List<ItemStack>> worn) { wornIn = worn; }

    /** What the player wears in the pool now, for systems that act on worn things (a worn flask: {@code WornFlask}). */
    public static List<ItemStack> worn(Player player) { return player == null ? List.of() : wornIn.apply(player); }

    /** Opens the pool to {@link Accessories#POOL_MAX} for this player, or puts it back; no change when it is so already. */
    public static void open(ServerPlayer player, boolean all) { opener.accept(player, all); }

    /** Set once at setup by the accessory mod's compat: sets the pool slots one source adds ({@link #grow}). */
    public static void provideGrow(Grower grow) { grower = grow; }

    /**
     * Sets the pool slots {@code source} (a path, such as {@code implant_frame}) adds for this player to {@code slots},
     * cut so the pool never passes {@link Accessories#POOL_MAX} ({@link Accessories#poolBonus}); 0 takes them away.
     * Transient: call it again after login and respawn (callers re-apply once a second). No change when it is so already.
     */
    public static void grow(ServerPlayer player, String source, int slots) { grower.grow(player, source, slots); }

    /** Puts one of the stack in a free pool slot; true when it went (or, on the client, would go) there. */
    public static boolean wear(Player player, ItemStack stack) {
        return player != null && fits(stack) && wearer.test(player, stack);
    }

    /** Whether the stack can be worn in the pool. */
    public static boolean fits(ItemStack stack) {
        return !stack.isEmpty() && fits.test(stack);
    }
}

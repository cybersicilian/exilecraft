package com.cybersicilian.exile_core.spellcraft.deck;

import com.cybersicilian.exile.rules.spellcraft.Card;
import com.cybersicilian.exile.rules.spellcraft.WandLoad;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * One mod's payload cards, as the deck runtime sees them (docs/progression/spellcraft.md, Cards and decks). Ars
 * Nouveau's parchment and Iron's scrolls are cards through their adapters ({@code compat/ars/ArsCards},
 * {@code compat/irons/IronsCards}); the runtime never names either mod. Deck cards are Core's own
 * ({@link DeckItems#DECK_CARD}) and need no source.
 */
public interface CardSource {
    /** What the rules see of {@code card}, if it is one of this source's cards. */
    Optional<Card.Payload> read(ItemStack card);

    /** A seated book is only a payload inside a modular vessel. Loose cards, runes and tomes keep their old inputs. */
    default Optional<Card.Payload> bound(ItemStack book) { return Optional.empty(); }
    default boolean unlocked(ServerPlayer holder,ItemStack stack) { return true; }
    default WandLoad.Demand demand(ItemStack stack,Card.Payload card,float burn) {
        return WandLoad.nativeCard(card,0);
    }

    /**
     * Whether {@code card} was found rather than written from words its holder knows: a found card has charges
     * (Noita's limited spells; {@code Casting.foundCharges}), spent one per cast, and goes quiet when they run out.
     */
    default boolean found(ItemStack card) { return false; }

    /**
     * Whether {@code card} is found for {@code holder}: a card of words they have learned spends no charges (Iron's
     * scrolls, Ian 2026-12-11, #3041). Defaults to {@link #found(ItemStack)}.
     */
    default boolean found(ServerPlayer holder, ItemStack card) { return found(card); }

    /**
     * Makes {@code card} go off for {@code caster}, from the caster or from {@code origin}, paying from the one bar.
     * Projectiles it spawns are found by the runtime (they join the level owned by the caster) and moved to the
     * origin, so a source moves only what isn't a projectile. Returns false when it fizzled (no Resonance, refused,
     * a spent card).
     */
    boolean fire(ServerPlayer caster, ItemStack card, Origin origin);

    /** Whether shaft spread can deflect this card. A contact spell needs the exact point the player selected. */
    default boolean usesSpread(ItemStack card) { return true; }

    /**
     * Whether {@link #fire} puts a card off at another point by itself (Ars resolves on the origin's target). When it
     * doesn't, the runtime stands the caster in at the point for the cast ({@code StandIn}, #2398), so whatever the
     * mod casts from the caster's eyes goes off there, flying or not.
     */
    default boolean placesItself() { return false; }

    /**
     * A card of this mod rolled at random for a found wand (#2403), its spell no rarer than {@code highestRarity}
     * ({@code Vessel.foundRarity}); empty when the source rolls none.
     */
    default java.util.Optional<ItemStack> roll(net.minecraft.util.RandomSource random, int highestRarity) {
        return java.util.Optional.empty();
    }

    /**
     * The words on {@code card} that {@code learner} doesn't know yet, by id (Iron's learned spells, Ars' known
     * glyphs), for unravelling a wand (#3042); empty when they know them all, or when this source teaches nothing.
     */
    default java.util.List<String> unknown(ServerPlayer learner, ItemStack card) { return java.util.List.of(); }

    /** Puts every word on {@code card} on {@code learner}'s known list (unravelling, #3042). */
    default void teach(ServerPlayer learner, ItemStack card) {}
}

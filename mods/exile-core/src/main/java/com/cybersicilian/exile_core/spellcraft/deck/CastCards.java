package com.cybersicilian.exile_core.spellcraft.deck;

import com.cybersicilian.exile.rules.spellcraft.Card;
import com.cybersicilian.exile.rules.spellcraft.Casting;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiPredicate;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * One draw, including any delayed plays. The rules reuse the original payload object for an Echo,
 * Divide or Repeat. Track it by identity so equal cards in different slots still pay separately.
 * The complete draw sets the circle. Only a successful play can spend a physical card's charge.
 */
final class CastCards {
    private final ItemStack vessel;
    private final List<ItemStack> original;
    private final List<Card> cards = new ArrayList<>();
    private final Map<Card.Payload, Integer> slots = new IdentityHashMap<>();
    private final Set<Card.Payload> paid = Collections.newSetFromMap(new IdentityHashMap<>());
    private int fired, fizzles;

    static CastCards deck(ItemStack vessel) { return new CastCards(vessel, DeckRuntime.cards(vessel)); }
    static CastCards page(ItemStack card) { return new CastCards(null, List.of(card)); }

    private CastCards(ItemStack vessel, List<ItemStack> stacks) {
        this.vessel = vessel;
        original = stacks;
        for (int i = 0; i < stacks.size(); i++) {
            Card card = DeckRuntime.card(stacks.get(i)).orElse(null);
            if (card == null) continue;
            cards.add(card);
            if (card instanceof Card.Payload payload) slots.put(payload, i);
        }
    }

    List<Card> cards() { return cards; }
    int fired() { return fired; }
    int fizzles() { return fizzles; }

    void play(ServerPlayer player, Card.Payload payload, BiPredicate<CardSource, ItemStack> cast) {
        if (tryPlay(player, payload, cast)) fired++;
        else fizzles++;
    }

    private boolean tryPlay(ServerPlayer player, Card.Payload payload, BiPredicate<CardSource, ItemStack> cast) {
        Integer slot = slots.get(payload);
        if (slot == null) return false;
        ItemStack card = original.get(slot);
        CardSource source = DeckRuntime.sourceOf(card).orElse(null);
        if (source == null) return false;
        if (paid.contains(payload) || !source.found(player, card)) return cast.test(source, card);

        // A Timer or Trigger may outlive an edit or another draw. Never write an old deck back.
        List<ItemStack> live = vessel == null ? original : DeckRuntime.cards(vessel);
        if (slot >= live.size() || !sameCard(card, live.get(slot))) return false;
        ItemStack stack = live.get(slot);
        Casting.Charges charges = stack.getOrDefault(DeckItems.CHARGES.get(), Casting.foundCharges(payload.circle()));
        if (charges.spent()) {
            Cue.no(player, Why.EMPTY);
            return false;
        }
        if (!cast.test(source, stack)) return false;
        paid.add(payload);
        stack.set(DeckItems.CHARGES.get(), charges.use());
        if (vessel != null) DeckRuntime.store(vessel, live);
        return true;
    }

    private static boolean sameCard(ItemStack initial, ItemStack live) {
        if (initial == live || ItemStack.isSameItemSameComponents(initial, live)) return true;
        ItemStack copy = initial.copy();
        copy.set(DeckItems.CHARGES.get(), live.get(DeckItems.CHARGES.get()));
        return ItemStack.isSameItemSameComponents(copy, live);
    }
}

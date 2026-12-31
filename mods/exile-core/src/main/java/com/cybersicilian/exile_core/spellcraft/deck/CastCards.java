package com.cybersicilian.exile_core.spellcraft.deck;

import com.cybersicilian.exile.rules.spellcraft.Card;
import com.cybersicilian.exile.rules.spellcraft.WandParts;
import com.cybersicilian.exile.rules.spellcraft.WandLoad;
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
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

/**
 * One draw, including any delayed plays. The rules reuse the original payload object for an Echo,
 * Divide or Repeat. Track it by identity so equal cards in different slots still pay separately.
 * The complete draw sets the circle. Only a successful play can spend a physical card's charge.
 */
final class CastCards {
    private final ItemStack vessel;
    private final List<ItemStack> original;
    private final VesselHolder.Frame frame;
    private boolean seated;
    private InteractionHand hand;
    private final Map<Card.Payload,CardSource> sources=new IdentityHashMap<>();
    private final List<Card> cards = new ArrayList<>();
    private final Map<Card.Payload, Integer> slots = new IdentityHashMap<>();
    private final Set<Card.Payload> paid = Collections.newSetFromMap(new IdentityHashMap<>());
    private int fired, fizzles;
    final com.cybersicilian.exile.rules.spellcraft.SpellStudy.Attempt study=
            new com.cybersicilian.exile.rules.spellcraft.SpellStudy.Attempt();

    static CastCards deck(ItemStack vessel) { return new CastCards(vessel, DeckRuntime.cards(vessel)); }
    static CastCards page(ItemStack card) { return new CastCards(null, List.of(card)); }

    CastCards(ItemStack vessel, List<ItemStack> stacks) {
        this.vessel = vessel;
        frame=vessel==null?null:VesselHolder.inspect(vessel);
        original = stacks;
        for (int i = 0; i < stacks.size(); i++) {
            ItemStack item=stacks.get(i);
            Card card = DeckRuntime.card(item).orElse(null);
            if (card==null && frame!=null) {
                card=DeckRuntime.inVessel(vessel,item).orElse(null);
                if (card!=null) seated=true;
            }
            if (card == null) continue;
            cards.add(card);
            if (card instanceof Card.Payload payload) {
                slots.put(payload,i);
                DeckRuntime.sourceOf(item).or(() -> DeckRuntime.binding(item)).ifPresent(s -> sources.put(payload,s));
            }
        }
    }

    List<Card> cards() { return cards; }
    ItemStack vessel() { return vessel; }
    VesselHolder.Frame frame() { return frame; }
    int size() { return original.size(); }
    boolean protectsItems() { return frame!=null && (seated || !frame.build().parts().isEmpty() || !frame.valid()); }
    boolean modern() { return frame!=null && (frame.checked() || protectsItems()); }
    WandParts.Build parts() { return frame==null?WandParts.Build.BARE:frame.build(); }
    int slot(Card.Payload p) { return slots.getOrDefault(p,-1); }
    ItemStack stack(Card.Payload p) { return original.get(slots.get(p)); }
    CardSource source(Card.Payload p) { return sources.get(p); }
    WandLoad.Demand demand(Card.Payload p) {
        var cost=parts().burn(frame.stats().binding().burn(),p.schoolTags());
        return source(p).demand(stack(p),p,cost);
    }
    // Keep the same hand and physical deck for a delayed or triggered play. Charge counters may legitimately change.
    boolean arm(ServerPlayer player) {
        if (!modern()) return true;
        hand=player.getMainHandItem()==vessel?InteractionHand.MAIN_HAND:
                player.getOffhandItem()==vessel?InteractionHand.OFF_HAND:null;
        return current(player);
    }
    boolean current(ServerPlayer player) {
        if (!modern()) return true;
        if (hand==null || !player.isAlive() || player.isSpectator() || player.getItemInHand(hand)!=vessel
                || vessel.getCount()!=1) return false;
        if (frame.stats().staff() && !(hand==InteractionHand.MAIN_HAND
                ?player.getOffhandItem():player.getMainHandItem()).isEmpty()) return false;
        if (!frame.equals(VesselHolder.inspect(vessel))) return false;
        var live=DeckRuntime.cards(vessel);
        if (live.size()!=size()) return false;
        for (int i=0;i<size();i++) if (!sameCard(original.get(i),live.get(i))) return false;
        return true;
    }
    int fired() { return fired; }
    int fizzles() { return fizzles; }

    void play(ServerPlayer player, Card.Payload payload, BiPredicate<CardSource, ItemStack> cast) {
        if (tryPlay(player, payload, cast)) fired++;
        else fizzles++;
    }

    private boolean tryPlay(ServerPlayer player, Card.Payload payload, BiPredicate<CardSource, ItemStack> cast) {
        Integer slot = slots.get(payload);
        if (slot == null || !current(player)) return false;
        ItemStack card = original.get(slot);
        CardSource source = source(payload);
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
        if (initial.getCount()!=live.getCount()) return false;
        if (initial == live || ItemStack.isSameItemSameComponents(initial, live)) return true;
        ItemStack copy = initial.copy();
        copy.set(DeckItems.CHARGES.get(), live.get(DeckItems.CHARGES.get()));
        return ItemStack.isSameItemSameComponents(copy, live);
    }
}

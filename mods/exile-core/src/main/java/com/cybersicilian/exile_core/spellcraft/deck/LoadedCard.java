package com.cybersicilian.exile_core.spellcraft.deck;

import com.cybersicilian.exile.rules.spellcraft.Card;
import com.cybersicilian.exile.rules.spellcraft.WandParts;
import java.util.function.Consumer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** A reference to one physical slot during a cast. Never writes an old snapshot over a changed vessel. */
public final class LoadedCard {
    private final CastCards cards;
    private final int slot;
    private final ItemStack card;
    private final Origin origin;

    LoadedCard(CastCards cards,Card.Payload payload,ItemStack card,Origin origin) {
        this.cards=cards;
        this.slot=cards.slot(payload);
        this.card=card;
        this.origin=origin;
    }
    public WandParts.Build parts() { return cards.parts(); }
    public com.cybersicilian.exile.rules.spellcraft.SpellStudy.Attempt attempt(){return cards.study;}
    public Origin origin() { return origin; }
    public ItemStack item() { return card; }
    public boolean seated(ServerPlayer p,ItemStack tool) {
        return slot>=0 && cards.frame()!=null && cards.vessel()!=null && ItemStack.isSameItemSameComponents(tool,card)
                && (p.getMainHandItem()==cards.vessel() || p.getOffhandItem()==cards.vessel()) && cards.current(p);
    }
    /** Called on the server thread to spend a stored rain drop on a still-equipped book. */
    public boolean update(ServerPlayer p,Consumer<ItemStack> change) {
        if (!seated(p,card)) return false;
        var deck=DeckRuntime.cards(cards.vessel());
        if (slot>=deck.size() || !ItemStack.isSameItemSameComponents(card,deck.get(slot))) return false;
        change.accept(card);
        deck.set(slot,card.copy());
        DeckRuntime.store(cards.vessel(),deck);
        p.getInventory().setChanged();
        return true;
    }
}

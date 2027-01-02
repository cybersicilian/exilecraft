package com.cybersicilian.exile_core.compat.ars.runes;

import com.cybersicilian.exile.rules.spellcraft.LogicCard;
import com.cybersicilian.exile_core.spellcraft.deck.DeckItems;
import com.cybersicilian.exile_core.wiring.Wiring;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

enum Mark {
    BLANK, BOLT, BRANCH, SEEK, REPEAT, RELAY(Items.GOLD_NUGGET),
    FORK(Items.PRISMARINE_SHARD), JOIN(Items.QUARTZ), COUNT,
    SWITCH(Items.LEVER), CALL(Items.ENDER_PEARL), RETURN(Items.ECHO_SHARD),
    STORE(Items.PAPER), READ(Items.BOOK), GATHER(Items.WHEAT_SEEDS),
    MATCH(Items.FLINT), PLACE(Items.FLOWER_POT), NURSERY(Items.BOWL), FEED(Items.CARROT), SYLLABLE;
    boolean survey(){return this==MATCH || this==PLACE || this==NURSERY || this==FEED;}
    // Retain the original fifteen textures and their save indices. The corners distinguish site controls.
    int sigil(){return switch(this){
        case MATCH->SEEK.ordinal();case PLACE->GATHER.ordinal();
        case NURSERY->STORE.ordinal();case FEED->SWITCH.ordinal();default->ordinal();
    };}
    final Item ingredient;
    Mark(){this(null);}
    Mark(Item ingredient){this.ingredient=ingredient;}
    // Only mounted instructions get the compatibility path. The socket returns its original item.
    static Mark installed(ItemStack stack) {
        return stack.is(Items.COMPARATOR) ? COUNT : of(stack);
    }

    static Mark of(ItemStack stack) {
        if(stack.isEmpty())return BLANK;
        if(Runes.SYLLABARY && stack.is(Runes.SIGN.get())) return SYLLABLE;
        if(stack.is(Wiring.TIMER_1S_ITEM.get()))return COUNT;
        if(stack.is(DeckItems.LOGIC_CARD.get())){
            LogicCard c=stack.get(DeckItems.LOGIC.get());
            if(c==null || stack.has(DeckItems.CHARGES.get()))return BLANK;
            return switch(c.kind()){
                case BRANCH -> BRANCH;
                case SEEK -> SEEK;
                case REPEAT -> REPEAT;
                default -> BLANK;
            };
        }
        for(var m:values())if(m.ingredient!=null && stack.is(m.ingredient)
                && (!m.survey() || RuneStock.plain(stack)))return m;
        return BLANK;
    }
}

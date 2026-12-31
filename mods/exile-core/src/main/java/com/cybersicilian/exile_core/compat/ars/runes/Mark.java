package com.cybersicilian.exile_core.compat.ars.runes;

import com.cybersicilian.exile.rules.spellcraft.LogicCard;
import com.cybersicilian.exile_core.spellcraft.deck.DeckItems;
import net.minecraft.world.item.*;

enum Mark {
    BLANK, BOLT, BRANCH, SEEK, REPEAT, RELAY(Items.GOLD_NUGGET),
    FORK(Items.PRISMARINE_SHARD), JOIN(Items.QUARTZ), COUNT(Items.COMPARATOR),
    SWITCH(Items.LEVER), CALL(Items.ENDER_PEARL), RETURN(Items.ECHO_SHARD),
    STORE(Items.PAPER), READ(Items.BOOK);
    final Item ingredient;
    Mark(){this(null);}
    Mark(Item ingredient){this.ingredient=ingredient;}
    static Mark of(ItemStack stack) {
        if(stack.isEmpty())return BLANK;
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
        for(var m:values())if(m.ingredient!=null && stack.is(m.ingredient))return m;
        return BLANK;
    }
}

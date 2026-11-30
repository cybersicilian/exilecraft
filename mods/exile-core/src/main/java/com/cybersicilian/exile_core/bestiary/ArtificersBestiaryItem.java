package com.cybersicilian.exile_core.bestiary;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * The Artificer's Bestiary in hand (design bible: the bestiary is a book): using it opens the Ledger on its Bestiary
 * page. The pages are the player's own, kept on them, so the item holds nothing and losing it loses nothing.
 */
public final class ArtificersBestiaryItem extends Item {
    public ArtificersBestiaryItem(Properties properties) { super(properties); }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide()) BestiaryInit.openBook.run();
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide());
    }
}

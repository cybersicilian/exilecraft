package com.cybersicilian.exile_core.hunt.pelt;

import com.cybersicilian.exile_core.hunt.HuntTrophies;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

/** A pelt rug, named for its species ("Tiger Rug"); its {@link HuntTrophies#TROPHY} goes onto the placed block. */
public final class PeltRugItem extends BlockItem {
    public PeltRugItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public Component getName(ItemStack stack) {
        return HuntTrophies.species(stack).flatMap(Pelts::type)
                .<Component>map(t -> Component.translatable("block.exile_core.pelt_rug.of", t.getDescription()))
                .orElseGet(() -> super.getName(stack));
    }
}

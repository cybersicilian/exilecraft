package com.cybersicilian.exile_frontier.foundry;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

/**
 * The Keeper's Crucible in hand. It is a vessel, so a crafting grid hands it back like a bucket: kindling magma cream
 * in it for the Slag Regent, or fitting it to an iron backpack, never costs the crucible a smeltery needs to alloy
 * (#930). One drops per player at the Foundry Keeper's kill.
 */
public final class KeepersCrucibleItem extends BlockItem {
    public KeepersCrucibleItem(Block block, Properties props) {
        super(block, props);
    }

    @Override
    public boolean hasCraftingRemainingItem(ItemStack stack) {
        return true;
    }

    @Override
    public ItemStack getCraftingRemainingItem(ItemStack stack) {
        return stack.copyWithCount(1);
    }
}

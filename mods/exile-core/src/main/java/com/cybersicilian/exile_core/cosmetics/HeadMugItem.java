package com.cybersicilian.exile_core.cosmetics;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.block.Block;

/** A head mug's item, named after its head: "Zombie Head Mug", or "Steve's Mug" for a player head. */
public final class HeadMugItem extends BlockItem {
    public HeadMugItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public Component getName(ItemStack stack) {
        ResolvableProfile profile = stack.get(DataComponents.PROFILE);
        if (profile != null && profile.name().isPresent()) {
            return Component.translatable(getDescriptionId() + ".player", profile.name().get());
        }
        Holder<Item> head = stack.get(HeadMugs.HEAD.get());
        if (head != null) return Component.translatable(getDescriptionId() + ".of", head.value().getDescription());
        return super.getName(stack);
    }
}

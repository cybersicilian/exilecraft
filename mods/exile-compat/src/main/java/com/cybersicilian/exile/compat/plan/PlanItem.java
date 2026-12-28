package com.cybersicilian.exile.compat.plan;

import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

/** Old saves keep their named page as a bookmark. The embedded blueprint is never executed. */
public final class PlanItem extends Item {
    public PlanItem(Properties props) { super(props); }

    static ResourceLocation bookmark(ItemStack stack) {
        return ResourceLocation.tryParse(stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY)
                .copyTag().getString("Plan"));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        if (level.isClientSide) com.cybersicilian.exile_core.ledger.client.LedgerClient.openBlueprint(bookmark(stack));
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}

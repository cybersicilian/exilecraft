package com.cybersicilian.exile_core.pottery;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;

/**
 * A fired crucible in hand. Place it on a fire to melt metal in it; carrying molten metal, use it on a clay mould to
 * pour. Its metal rides along as {@link Molten} item data, and goes back into the block when it is set down again.
 */
public class CrucibleItem extends BlockItem {
    public CrucibleItem(Block block, Properties props) { super(block, props); }

    @Override
    public void inventoryTick(ItemStack stack, net.minecraft.world.level.Level level,
                              net.minecraft.world.entity.Entity owner, int slot, boolean selected) {
        super.inventoryTick(stack, level, owner, slot, selected);
        if (level.isClientSide() || level.getGameTime() % 5 != 0) return;
        Molten metal = stack.get(PotteryRegistry.MOLTEN.get());
        if (metal != null && metal.heat() > 0) stack.set(PotteryRegistry.MOLTEN.get(), metal.advance(false, 5));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, ctx, tooltip, flag);
        Molten m = stack.get(PotteryRegistry.MOLTEN.get());
        if (m != null) {
            tooltip.add(Component.translatable("exile_core.pottery.crucible.tooltip", Molten.fluidName(m.fluid()), m.amount(),
                    CrucibleBlockEntity.CAPACITY).withStyle(ChatFormatting.GOLD));
            tooltip.add(Component.translatable(m.frozen() ? "exile_core.pottery.crucible.remelt"
                    : "exile_core.pottery.crucible.tooltip_pour").withStyle(ChatFormatting.GRAY));
        } else {
            tooltip.add(Component.translatable("exile_core.pottery.crucible.tooltip_empty").withStyle(ChatFormatting.GRAY));
        }
    }
}

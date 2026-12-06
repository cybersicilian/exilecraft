package com.cybersicilian.exile_frontier.registry;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * A plain item that says what it is for: its tooltip is the lang line {@code <description id>.lore}, in grey. For a
 * boss's drop that does nothing in the hand yet (its core before its use is built, its material before Tinkers takes
 * it). An item with its own behaviour writes its own tooltip.
 */
public class LoreItem extends Item {
    public LoreItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable(getDescriptionId() + ".lore").withStyle(ChatFormatting.GRAY));
    }
}

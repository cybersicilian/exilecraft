package com.cybersicilian.exile_core.gadget;

import com.cybersicilian.exile.rules.gadget.Wings;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** A pair of wings ({@link Wings}): worn on the back; its tooltip says how all wings fly, then its own verb. */
public final class WingItem extends Item {
    private final Wings.Wing wing;

    public WingItem(Wings.Wing wing, Properties props) {
        super(props);
        this.wing = wing;
    }

    public Wings.Wing wing() { return wing; }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.exile_core.wings").withStyle(ChatFormatting.GRAY));
        if (wing.verb() != Wings.Verb.FLAP) {
            lines.add(Component.translatable(getDescriptionId() + ".desc").withStyle(ChatFormatting.GOLD));
        }
    }
}

package com.cybersicilian.exile_core.boost;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** A drive shard or an echo core: seated into a machine's upgrade slot by right-clicking it ({@link MachineBoosts}). */
public final class BoostItem extends Item {
    private final boolean echo;

    public BoostItem(Properties props, boolean echo) {
        super(props);
        this.echo = echo;
    }

    /** True for the echo core, false for the drive shard. */
    public boolean echo() { return echo; }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable(getDescriptionId() + ".desc").withStyle(ChatFormatting.GRAY));
    }
}

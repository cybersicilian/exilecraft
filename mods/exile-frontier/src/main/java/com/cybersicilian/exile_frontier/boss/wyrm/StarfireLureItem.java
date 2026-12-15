package com.cybersicilian.exile_frontier.boss.wyrm;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * The Starfire lure (docs/bosses/17-crucible-wyrm.md § Summon and arena; #3459): a bead of glass on a Pyrrhium hook.
 * Used on the Casting Stone at the end of the Strand's pier ({@link CastingStoneBlock}), it is cast into the Crucible
 * and the Wyrm comes for it. The stone keeps the rod, so the lure is all a caller carries. One is spent a call; a
 * repeat kill drops the next.
 */
public class StarfireLureItem extends Item {
    public StarfireLureItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.exile_frontier.starfire_lure.lore").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }
}

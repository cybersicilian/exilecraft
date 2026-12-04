package com.cybersicilian.exile_core.vanity;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.entity.BannerPatternLayers;

/**
 * A cloak: a banner cut to be worn on the back, in the vanity cape place. Its look is two components it shares with
 * banners and shields, {@code base_color} and {@code banner_patterns}, so the loom designs it (on the banner first).
 */
public class CloakItem extends Item {
    public CloakItem(Properties props) { super(props); }

    /** A plain cloak of colour {@code c}. */
    public static ItemStack of(DyeColor c) {
        ItemStack s = new ItemStack(Vanity.CLOAK.get());
        s.set(DataComponents.BASE_COLOR, c);
        return s;
    }

    public static DyeColor color(ItemStack s) { return s.getOrDefault(DataComponents.BASE_COLOR, DyeColor.WHITE); }

    public static BannerPatternLayers patterns(ItemStack s) {
        return s.getOrDefault(DataComponents.BANNER_PATTERNS, BannerPatternLayers.EMPTY);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("color.minecraft." + color(stack).getName()).withStyle(ChatFormatting.GRAY));
        for (BannerPatternLayers.Layer l : patterns(stack).layers()) lines.add(l.description().copy().withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("exile_core.vanity.cloak_hint").withStyle(ChatFormatting.DARK_GRAY));
    }
}

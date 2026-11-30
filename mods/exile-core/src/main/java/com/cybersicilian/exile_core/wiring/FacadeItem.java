package com.cybersicilian.exile_core.wiring;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;

/**
 * A facade: painted at the bench ({@link FacadePaintRecipe}), then used on a wire tile to cover it with the paint's
 * look. The block itself is in {@link Wiring#FACADE_PAINT}.
 */
public final class FacadeItem extends Item {
    public final FacadeKind kind;

    public FacadeItem(FacadeKind kind, Properties props) {
        super(props);
        this.kind = kind;
    }

    /** A facade of {@code kind} painted as {@code paint}. */
    public static ItemStack painted(FacadeKind kind, Block paint) {
        ItemStack s = new ItemStack(Wiring.facade(kind));
        s.set(Wiring.FACADE_PAINT.get(), paint);
        return s;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        Block paint = stack.get(Wiring.FACADE_PAINT.get());
        tooltip.add(paint == null
                ? Component.translatable("tooltip.exile_core.facade.unpainted").withStyle(ChatFormatting.GRAY)
                : Component.translatable("tooltip.exile_core.facade.painted", paint.getName()).withStyle(ChatFormatting.GRAY));
        if (kind.hidesWires) tooltip.add(Component.translatable("tooltip.exile_core.facade.transparent").withStyle(ChatFormatting.DARK_GRAY));
        if (kind.hardened) tooltip.add(Component.translatable("tooltip.exile_core.facade.hardened").withStyle(ChatFormatting.DARK_GRAY));
    }
}

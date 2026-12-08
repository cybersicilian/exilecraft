package com.hbm.ntm.rbmk;

import com.hbm.ntm.rbmk.sim.Rod;
import com.hbm.ntm.rbmk.sim.RodSpec;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * An RBMK fuel rod or neutron source (upstream {@code ItemRBMKRod}; its physics are {@link RodSpec}). One per stack. A
 * used rod carries {@link RodData}; its tooltip gives what is left and how hot it is, plain, with numbers.
 */
public final class FuelRodItem extends Item {
    public final RodSpec spec;

    public FuelRodItem(RodSpec spec, Properties props) {
        super(props.stacksTo(1));
        this.spec = spec;
    }

    /** The rod in {@code stack}: its saved state, or fresh. */
    public static Rod rodOf(ItemStack stack) {
        FuelRodItem item = (FuelRodItem) stack.getItem();
        RodData data = stack.get(RbmkRegistry.ROD.get());
        return data == null ? Rod.fresh(item.spec) : data.rod(item.spec);
    }

    /** A stack holding {@code rod}. */
    public static ItemStack stackOf(Rod rod) {
        ItemStack stack = new ItemStack(RbmkRegistry.ROD_ITEMS.get(rod.spec).get());
        stack.set(RbmkRegistry.ROD.get(), RodData.of(rod));
        return stack;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
        Rod rod = rodOf(stack);
        RodSpec into = rod.spec.bredInto();
        if (into != null) {
            lines.add(Component.translatable("item.hbm.rbmk_fuel.bred", Math.round(rod.bredShare() * 1000) / 10.0).withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("item.hbm.rbmk_fuel.breeds", RbmkRegistry.ROD_ITEMS.get(into).get().getDescription())
                    .withStyle(ChatFormatting.GRAY));
        } else
            lines.add(Component.translatable("item.hbm.rbmk_fuel.left", Math.round(rod.enrichment() * 1000) / 10.0).withStyle(ChatFormatting.GRAY));
        if (rod.hull > 20)
            lines.add(Component.translatable("item.hbm.rbmk_fuel.hull", Math.round(rod.hull), Math.round(rod.spec.meltingPoint))
                    .withStyle(rod.handSafe() ? ChatFormatting.GRAY : ChatFormatting.RED));
        if (rod.xenon >= 0.5) lines.add(Component.translatable("item.hbm.rbmk_fuel.xenon", Math.round(rod.xenon)).withStyle(ChatFormatting.DARK_PURPLE));
        if (rod.spec.source()) lines.add(Component.translatable("item.hbm.rbmk_fuel.source").withStyle(ChatFormatting.GRAY));
    }
}

package com.cybersicilian.exile_tinkers.jewel;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * A wearable jewel assembled on the bench ({@link Jewelry#RING}, {@link Jewelry#PENDANT}, {@link Jewelry#CIRCLET};
 * #684). Lives in {@code #exile_core:accessories} so it fits the generic accessory pool, belongs to the
 * {@code exile_tinkers:accessory} Apotheosis category, carries its sockets and gems, and can join accessory
 * combinations.
 */
public class JewelItem extends Item {
    private final int defaultSockets;

    public JewelItem(Properties props, int defaultSockets) {
        super(props);
        this.defaultSockets = defaultSockets;
    }

    public int defaultSockets() {
        return defaultSockets;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        JewelBuild build = stack.get(Jewelry.JEWEL_BUILD.get());
        if (build == null) {
            return;
        }
        tooltip.add(Component.translatable("tooltip.exile_tinkers.jewel.grade",
                Component.translatable("exile_tinkers.quality." + build.grade().name().toLowerCase()))
                .withStyle(ChatFormatting.GRAY));
        if (JewelTraits.isSilverWarded(stack)) {
            tooltip.add(Component.translatable("tooltip.exile_tinkers.jewel.silver_ward")
                    .withStyle(ChatFormatting.AQUA));
        }
        if (JewelTraits.isResonant(stack)) {
            tooltip.add(Component.translatable("tooltip.exile_tinkers.jewel.electrum_resonant")
                    .withStyle(ChatFormatting.LIGHT_PURPLE));
        }
    }
}

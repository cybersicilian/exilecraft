package com.cybersicilian.exile_tinkers.act0.client;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.act0.Act0;
import com.cybersicilian.exile_tinkers.act0.knapping.KnapTable;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** Says on the stone itself how knapping works, so nobody has to ask: lay it, choose a head, strike the chips. */
@EventBusSubscriber(modid = ExileTinkers.MODID, value = Dist.CLIENT)
public final class KnapTooltips {
    private KnapTooltips() {
    }

    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        List<Component> lines = event.getToolTip();
        if (stack.is(Act0.KNAPPING_STONES)) {
            // the table is server data: in single player it's here, on a remote client fall back to the tag alone
            Optional<KnapTable.Stone> row = KnapTable.stoneFor(stack);
            if (row.isPresent() && !row.get().knappable()) {
                lines.add(Component.translatable("exile_tinkers.knapping.tip.soft").withStyle(ChatFormatting.GRAY));
            } else {
                lines.add(Component.translatable("exile_tinkers.knapping.tip.lay").withStyle(ChatFormatting.GRAY));
                lines.add(Component.translatable("exile_tinkers.knapping.tip.choose").withStyle(ChatFormatting.DARK_GRAY));
            }
        }
        if (stack.is(Act0.HAMMERSTONES)) {
            lines.add(Component.translatable("exile_tinkers.knapping.tip.strike").withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}

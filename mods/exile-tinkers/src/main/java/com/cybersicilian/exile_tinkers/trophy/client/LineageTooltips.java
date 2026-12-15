package com.cybersicilian.exile_tinkers.trophy.client;

import com.cybersicilian.exile.rules.combat.Lineage;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.trophy.LineageTool;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import slimeknights.tconstruct.library.tools.item.IModifiable;

/** A Lineage tool's line (#1175): woken, or that it could be woken at the Starforge. */
@EventBusSubscriber(modid = ExileTinkers.MODID, value = Dist.CLIENT)
public final class LineageTooltips {
    private LineageTooltips() {}

    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (stack.isEmpty() || !(stack.getItem() instanceof IModifiable)) return;
        if (LineageTool.woken(stack)) {   // the mark is on the tool, so it shows even where the ladder isn't loaded
            event.getToolTip().add(Component.translatable("exile_tinkers.lineage.woken")
                    .withStyle(ChatFormatting.LIGHT_PURPLE));
            return;
        }
        int keepers = LineageTool.keepers(stack).size();
        if (keepers >= Lineage.MIN_RUNGS) {
            event.getToolTip().add(Component.translatable("exile_tinkers.lineage.sleeping", keepers)
                    .withStyle(ChatFormatting.DARK_PURPLE));
        }
    }
}

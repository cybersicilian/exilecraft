package com.cybersicilian.exile_tinkers.modifier.client;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.modifier.AfflictionGear;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/** Displays Heartseeker's live blood charge on its tooltip (#3310). */
@EventBusSubscriber(modid = ExileTinkers.MODID, value = Dist.CLIENT)
public final class AfflictionGearTooltips {
    private AfflictionGearTooltips() {}

    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (stack.isEmpty() || !(stack.getItem() instanceof IModifiable) || !ToolStack.isInitialized(stack)) return;
        if (ToolStack.from(stack).getModifierLevel(AfflictionGear.BLOOD_CHARGED) <= 0) return;
        int charge = AfflictionGear.bloodCharge(stack);
        List<Component> lines = event.getToolTip();
        if (charge >= AfflictionGear.MAX_CHARGE) {
            lines.add(Component.translatable("exile_tinkers.heartseeker.charged").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
        } else {
            lines.add(Component.translatable("exile_tinkers.heartseeker.charge", charge, AfflictionGear.MAX_CHARGE)
                    .withStyle(ChatFormatting.RED));
        }
    }
}

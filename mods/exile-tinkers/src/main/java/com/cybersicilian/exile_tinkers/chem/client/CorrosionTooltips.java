package com.cybersicilian.exile_tinkers.chem.client;

import com.cybersicilian.exile.rules.chemistry.Corrosion;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.chem.ToolCorrosion;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.library.tools.part.IMaterialItem;

/**
 * Corrosion on the tooltip (#982): a Tinkers part says what the wet does to its material, and a tool what it does to
 * the tool as built, with "oiled" while an oiling holds. Inert materials say nothing.
 */
@EventBusSubscriber(modid = ExileTinkers.MODID, value = Dist.CLIENT)
public final class CorrosionTooltips {
    private CorrosionTooltips() {}

    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (stack.isEmpty()) return;
        Corrosion.Kind kind;
        if (stack.getItem() instanceof IModifiable) {
            if (!ToolStack.isInitialized(stack)) return;
            kind = ToolCorrosion.kind(ToolStack.from(stack));
        } else if (stack.getItem() instanceof IMaterialItem) {
            MaterialVariantId material = IMaterialItem.getMaterialFromStack(stack);
            kind = ToolCorrosion.kind(material.getId().toString());
        } else {
            return;
        }
        switch (kind) {
            case RUSTS -> {
                var level = Minecraft.getInstance().level;
                boolean oiled = level != null && ToolCorrosion.oiled(stack, level.getGameTime());
                event.getToolTip().add(Component.translatable(oiled ? "exile_tinkers.corrosion.oiled" : "exile_tinkers.corrosion.rusts")
                        .withStyle(oiled ? ChatFormatting.GOLD : ChatFormatting.RED));
            }
            case PATINAS -> event.getToolTip().add(Component.translatable("exile_tinkers.corrosion.patinas").withStyle(ChatFormatting.DARK_AQUA));
            case RESISTS -> event.getToolTip().add(Component.translatable("exile_tinkers.corrosion.resists").withStyle(ChatFormatting.GRAY));
            default -> { }
        }
    }
}

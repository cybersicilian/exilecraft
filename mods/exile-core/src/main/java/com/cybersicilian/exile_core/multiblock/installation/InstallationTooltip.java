package com.cybersicilian.exile_core.multiblock.installation;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

@EventBusSubscriber(modid = ExileCore.MODID, value = Dist.CLIENT)
public final class InstallationTooltip {
    private InstallationTooltip() {}

    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent event) {
        String id = BuiltInRegistries.ITEM.getKey(event.getItemStack().getItem()).toString();
        var plan = Installation.find(id);
        if (plan == null) return;
        var lines = event.getToolTip();
        boolean expanded = Screen.hasShiftDown();
        String text = plan.part() != null && !plan.itemId().equals(id)
                ? plan.count() + " × " + plan.title() : plan.name();
        lines.add(Component.translatableWithFallback("exile_core.installation.header",
                "Act %s · %s", plan.act(), text).withStyle(ChatFormatting.GOLD));
        if (!expanded) {
            lines.add(Component.translatableWithFallback("exile_core.installation.expand",
                    "Shift · Construction").withStyle(ChatFormatting.DARK_GRAY));
            return;
        }
        if (plan.cores() > 0) lines.add(Component.translatableWithFallback(
                "exile_core.installation.cores", "%s × Machine Core · choose grade per slot",
                plan.cores()).withStyle(ChatFormatting.AQUA));
        if (plan.fluid() != null) lines.add(Component.translatableWithFallback(
                "exile_core.installation.pour", "%s mB per controller", plan.amount()).withStyle(ChatFormatting.AQUA));
        if (plan.cap() != null) lines.add(Component.translatableWithFallback(
                "exile_core.installation.cap." + plan.cap(), plan.cap().equals("speed")
                    ? "Brass service core · +25% work rate"
                    : "Brass service core · +20% efficiency").withStyle(ChatFormatting.AQUA));
        String note = Component.translatableWithFallback("exile_core.installation.note."
                + (plan.part() == null ? id.replace(':', '.') : plan.part()), plan.note()).getString();
        String line = "";
        for (String word : note.split(" ")) {
            if (line.length() + word.length() > 44 && !line.isEmpty()) {
                lines.add(Component.literal(line).withStyle(ChatFormatting.GRAY));
                line = "";
            }
            line += (line.isEmpty() ? "" : " ") + word;
        }
        if (!line.isEmpty()) lines.add(Component.literal(line).withStyle(ChatFormatting.GRAY));
    }
}

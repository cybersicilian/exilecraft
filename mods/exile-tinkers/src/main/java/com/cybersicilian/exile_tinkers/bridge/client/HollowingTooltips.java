package com.cybersicilian.exile_tinkers.bridge.client;

import com.cybersicilian.exile.rules.gear.HollowingRules.Outcome;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.bridge.Hollowing;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** Displays the irreversible Hollowed mark and its outcome on affixed gear (#3244). */
@EventBusSubscriber(modid = ExileTinkers.MODID, value = Dist.CLIENT)
public final class HollowingTooltips {
    private HollowingTooltips() {}

    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        Optional<Outcome> outcome = Hollowing.outcomeOf(stack);
        if (outcome.isEmpty()) return;
        List<Component> lines = event.getToolTip();
        lines.add(Component.translatable("exile_tinkers.hollowing.badge").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD));
        Outcome o = outcome.get();
        if (o == Outcome.OVERCAP) {
            int pct = Math.round(Hollowing.overcapBonus(stack) * 100f);
            lines.add(Component.translatable("exile_tinkers.hollowing.outcome.overcap", pct).withStyle(ChatFormatting.LIGHT_PURPLE));
        } else {
            ChatFormatting color = o == Outcome.ADD_SOCKET ? ChatFormatting.AQUA : ChatFormatting.RED;
            lines.add(Component.translatable("exile_tinkers.hollowing.outcome." + o.id()).withStyle(color));
        }
    }
}

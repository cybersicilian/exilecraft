package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.hollowstar.HollowGear;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** Which Hollow Star defences would this swap actually change? Optional fittings use Frontier's existing adapters. */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID, value = Dist.CLIENT)
public final class HollowFittingTip {
    private HollowFittingTip() {}

    @SubscribeEvent
    public static void inspect(ItemTooltipEvent event) {
        var player = event.getEntity();
        if (player == null || event.getItemStack().isEmpty()) return;
        var result = HollowGear.compare(player, event.getItemStack());
        add(event, "draw", result.draw());
        add(event, "heat", result.heat());
    }

    private static void add(ItemTooltipEvent event, String force, HollowGear.Change change) {
        if (change == HollowGear.Change.NONE) return;
        String key = "exile_frontier.fitting." + force + "." + change.name().toLowerCase(Locale.ROOT);
        var colour = switch (change) {
            case GAIN -> ChatFormatting.AQUA;
            case LOSE -> ChatFormatting.GOLD;
            default -> ChatFormatting.GRAY;
        };
        event.getToolTip().add(Component.translatable(key).withStyle(colour));
    }
}

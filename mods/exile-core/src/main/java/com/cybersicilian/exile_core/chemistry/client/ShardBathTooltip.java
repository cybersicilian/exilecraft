package com.cybersicilian.exile_core.chemistry.client;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.chemistry.ShardBath;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** A doped shard, crystal or vessel names its element and the school it is tuned to (#1123). */
@EventBusSubscriber(modid = ExileCore.MODID, value = Dist.CLIENT)
public final class ShardBathTooltip {
    private ShardBathTooltip() {
    }

    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent event) {
        ShardBath.of(event.getItemStack()).ifPresent(d -> event.getToolTip().add(Component.translatable(
                "exile_core.shard_bath.doped", Component.translatable("exile_core.element." + d.element()),
                Component.translatable("school.irons_spellbooks." + d.school())).withStyle(ChatFormatting.LIGHT_PURPLE)));
    }
}

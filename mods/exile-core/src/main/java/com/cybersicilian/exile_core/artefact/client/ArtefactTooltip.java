package com.cybersicilian.exile_core.artefact.client;

import com.cybersicilian.exile_core.artefact.Artefacts;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * An Artefact's card: its mark under the name (a star and one plain line), so it reads apart from a prefab at a
 * glance. A pending one (a shop's listing) says it becomes the holder's when taken.
 */
public final class ArtefactTooltip {
    private ArtefactTooltip() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(ArtefactTooltip::onTooltip);
    }

    private static void onTooltip(ItemTooltipEvent e) {
        Artefacts.mark(e.getItemStack()).ifPresent(m -> {
            String key = m.pending() ? "tooltip.exile_core.artefact.pending" : "tooltip.exile_core.artefact";
            int at = Math.min(1, e.getToolTip().size());
            e.getToolTip().add(at, Component.translatable(key).withStyle(ChatFormatting.GOLD));
        });
    }
}

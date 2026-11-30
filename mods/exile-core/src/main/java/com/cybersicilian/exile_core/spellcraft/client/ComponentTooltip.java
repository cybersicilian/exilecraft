package com.cybersicilian.exile_core.spellcraft.client;

import com.cybersicilian.exile.rules.spellcraft.School;
import com.cybersicilian.exile_core.spellcraft.Spellcraft;
import java.util.List;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * D&D's components (docs/progression/spellcraft.md, Casting feel): a school's reagent (any item in Iron's
 * {@code <school>_focus} tag) says so on its tooltip, "Component: writes Fire words". The same item is the focus that
 * makes a dual-cast in the off hand.
 */
public final class ComponentTooltip {
    private ComponentTooltip() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(ItemTooltipEvent.class, ComponentTooltip::onTooltip);
    }

    private static void onTooltip(ItemTooltipEvent event) {
        Set<School> schools = Spellcraft.body().focusSchools(event.getItemStack());
        List<Component> lines = event.getToolTip();
        if (schools.isEmpty() || lines.isEmpty()) return;
        for (School s : School.values()) {
            if (!schools.contains(s)) continue;
            lines.add(Math.min(1, lines.size()), Component.translatable("exile_core.spellcraft.component",
                    Component.translatable("exile_core.spellcraft.school." + s.id())).withStyle(ChatFormatting.DARK_AQUA));
        }
    }
}

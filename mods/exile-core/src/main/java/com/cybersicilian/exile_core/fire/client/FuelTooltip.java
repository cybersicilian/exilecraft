package com.cybersicilian.exile_core.fire.client;

import com.cybersicilian.exile.rules.units.EnergyUnits;
import com.cybersicilian.exile_core.fire.FuelTable;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * A fuel's energy on its tooltip, in the pack's units (#35): "Fuel: 4 MJ (80 s at 50 kW)" for coal. The number is
 * the one fuel table's ({@link FuelTable}), so the tooltip, fires, kilns and furnaces agree.
 */
public final class FuelTooltip {
    private FuelTooltip() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(FuelTooltip::tooltip);
    }

    private static void tooltip(ItemTooltipEvent e) {
        ItemStack stack = e.getItemStack();
        if (!FuelTable.burnable(stack)) return;
        double joules = FuelTable.joules(stack);
        if (joules <= 0) return;
        String seconds = String.valueOf(Math.round(joules / EnergyUnits.BURNER_WATTS));
        e.getToolTip().add(Component.translatable("tooltip.exile_core.fuel", EnergyUnits.format(joules, "J"), seconds,
                EnergyUnits.burner()).withStyle(ChatFormatting.GRAY));
    }
}

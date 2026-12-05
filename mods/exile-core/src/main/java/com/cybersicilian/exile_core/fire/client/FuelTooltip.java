package com.cybersicilian.exile_core.fire.client;

import com.cybersicilian.exile.rules.units.EnergyUnits;
import com.cybersicilian.exile_core.fire.FuelTable;
import com.cybersicilian.exile_core.ui.client.IconLine;
import com.cybersicilian.exile_core.ui.client.IconLine.Piece;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * A fuel's energy on its tooltip, in the pack's units (#35): "Fuel: 4 MJ (80 s at 50 kW)" for coal. The number is
 * the one fuel table's ({@link FuelTable}), so the tooltip, fires, kilns and furnaces agree. Drawn as a flame with the
 * energy and a clock with the seconds ({@link IconLine}); Alt gives the words.
 */
public final class FuelTooltip {
    /** The furnace's own flame, the pack's icon for burning. */
    private static final ResourceLocation FLAME = ResourceLocation.withDefaultNamespace("container/furnace/lit_progress");
    private static final int GRAY = 0xFFAAAAAA;

    private FuelTooltip() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(FuelTooltip::tooltip);
        NeoForge.EVENT_BUS.addListener(FuelTooltip::icons);
    }

    private static void tooltip(ItemTooltipEvent e) {
        double joules = joules(e.getItemStack());
        if (joules > 0) e.getToolTip().add(words(joules));
    }

    private static void icons(RenderTooltipEvent.GatherComponents e) {
        double joules = joules(e.getItemStack());
        if (joules <= 0) return;
        IconLine.swap(e.getTooltipElements(), words(joules), List.of(
                Piece.sprite(FLAME, 14, 14), Piece.gap(1), Piece.text(EnergyUnits.format(joules, "J"), GRAY),
                Piece.gap(4), Piece.small(new ItemStack(Items.CLOCK)), Piece.text(seconds(joules) + " s", GRAY)));
    }

    private static double joules(ItemStack stack) {
        return !stack.isEmpty() && FuelTable.burnable(stack) ? FuelTable.joules(stack) : 0;
    }

    private static Component words(double joules) {
        return Component.translatable("tooltip.exile_core.fuel", EnergyUnits.format(joules, "J"),
                String.valueOf(seconds(joules)), EnergyUnits.burner()).withStyle(ChatFormatting.GRAY);
    }

    private static long seconds(double joules) { return Math.round(joules / EnergyUnits.BURNER_WATTS); }
}

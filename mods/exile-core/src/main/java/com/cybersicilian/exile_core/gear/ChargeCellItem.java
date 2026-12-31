package com.cybersicilian.exile_core.gear;

import com.cybersicilian.exile.rules.units.PhysicalUnits;
import com.cybersicilian.exile.rules.ChargeCell;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** A charge cell ({@link ChargeCells}): its bar is its charge, its tooltip the shots it holds. */
public final class ChargeCellItem extends Item {
    private static final int BAR = 0xE8C84A; // lamp-filament amber: charge, not mana

    public ChargeCellItem(Properties props) {
        super(props);
    }

    @Override
    public boolean isBarVisible(ItemStack stack) { return true; }

    @Override
    public int getBarWidth(ItemStack stack) { return ChargeCell.bar(ChargeCells.charge(stack), 13); }

    @Override
    public int getBarColor(ItemStack stack) { return BAR; }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
        int energy = ChargeCells.charge(stack);
        lines.add(Component.translatable("exile_core.charge_cell.shots", ChargeCell.rounds(energy),
                ChargeCell.rounds(ChargeCell.CAPACITY), PhysicalUnits.stored(energy)).withStyle(ChatFormatting.YELLOW));
        lines.add(Component.translatable("exile_core.charge_cell.hint").withStyle(ChatFormatting.GRAY));
    }
}

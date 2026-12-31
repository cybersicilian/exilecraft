package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile.rules.units.PhysicalUnits;
import com.cybersicilian.exile.rules.units.EnergyUnits;
import com.cybersicilian.exile.rules.units.FluidFuel;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/** Create already shows shaft power on the gauge. Add the cost per kilometre when moving. */
public final class EnginePower {
    /** Below this (metres a second, a brisk walk) the reader is taken as standing, and no per-km line shows. */
    static final double MOVING = 1.5;
    /** Create's goggle lines are indented by four spaces under their heading. */
    private static final String INDENT = "    ";

    private EnginePower() {}

    public static boolean addLines(List<Component> tooltip, double su) {
        if (!(su > 0)) return false;
        double speed = TravelSpeed.metresPerSecond();
        if (speed < MOVING) return false;
        double perKm = FluidFuel.megajoulesPerKm(su * EnergyUnits.WATTS_PER_SU, speed);
        tooltip.add(Component.literal(INDENT).append(Component.translatable("exile_core.goggles.per_km",
                Component.literal(EnergyUnits.format(perKm * 1_000_000, "J")).withStyle(ChatFormatting.GOLD),
                Component.literal(PhysicalUnits.SPEED.show(speed, 1))).withStyle(ChatFormatting.GRAY)));
        return true;
    }
}

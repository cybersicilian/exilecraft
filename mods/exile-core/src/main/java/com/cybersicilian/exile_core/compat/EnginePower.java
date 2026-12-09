package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile.rules.units.EnergyUnits;
import com.cybersicilian.exile.rules.units.FluidFuel;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/**
 * An engine's output in the pack's units on its goggle readout (#2607, #35): every Create generator (water wheels,
 * steam engines, Diesel Generators' engines, Simulated's portable engine...) adds its power in watts under Create's own
 * su figure (one su is {@link EnergyUnits#WATTS_PER_SU} W), and, while the player reading it is travelling, what that
 * power costs per kilometre at the speed they are going now ({@link TravelSpeed}, {@link FluidFuel#megajoulesPerKm}),
 * so an engine on a moving vehicle shows its economy at cruise. Vanilla types only, so Create's mixin
 * ({@code mixin/compat/create/GeneratorPowerReadoutMixin}) and any other machine's readout can call it.
 */
public final class EnginePower {
    /** Below this (metres a second, a brisk walk) the reader is taken as standing, and no per-km line shows. */
    static final double MOVING = 1.5;
    /** Create's goggle lines are indented by four spaces under their heading. */
    private static final String INDENT = "    ";

    private EnginePower() {}

    /** Adds the power line for {@code su} turned out, and a per-km line while travelling; false when it added nothing. */
    public static boolean addLines(List<Component> tooltip, double su) {
        if (!(su > 0)) return false;
        double watts = su * EnergyUnits.WATTS_PER_SU;
        tooltip.add(Component.literal(INDENT).append(Component.translatable("exile_core.goggles.power",
                Component.literal(EnergyUnits.stress(su)).withStyle(ChatFormatting.GOLD)).withStyle(ChatFormatting.GRAY)));
        double speed = TravelSpeed.metresPerSecond();
        if (speed >= MOVING) {
            double perKm = FluidFuel.megajoulesPerKm(watts, speed);
            tooltip.add(Component.literal(INDENT).append(Component.translatable("exile_core.goggles.per_km",
                    Component.literal(EnergyUnits.format(perKm * 1_000_000, "J")).withStyle(ChatFormatting.GOLD),
                    Component.literal(String.format("%.0f", speed * 3.6))).withStyle(ChatFormatting.GRAY)));
        }
        return true;
    }
}

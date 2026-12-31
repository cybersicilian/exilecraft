package com.cybersicilian.exile_core.mixin.compat.voltaic;

import com.cybersicilian.exile.rules.units.EnergyUnits;
import com.cybersicilian.exile.rules.units.PhysicalUnits;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import voltaic.api.electricity.formatting.ChatFormatter;
import voltaic.api.electricity.formatting.DisplayUnits;
import voltaic.api.electricity.formatting.IDisplayUnit;

/** VoltaicFe exchanges one internal joule for one FE. TransferPack.getWatts already includes 20 ticks/s.
 * Convert each alternative display entry point once. Never change transfer quantities or rated voltage. */
@Mixin(value = ChatFormatter.class, remap = false)
abstract class VoltaicUnitsMixin {
    @Inject(method = "getChatDisplay(DLvoltaic/api/electricity/formatting/IDisplayUnit;IZ)Lnet/minecraft/network/chat/MutableComponent;",
            at = @At("HEAD"), cancellable = true)
    private static void exile$reading(double value, IDisplayUnit unit, int places, boolean shortName,
                                      CallbackInfoReturnable<MutableComponent> cir) {
        exile$display(value, unit, cir);
    }

    @Inject(method = "getChatDisplaySimple", at = @At("HEAD"), cancellable = true)
    private static void exile$simple(double value, IDisplayUnit unit, int places, CallbackInfoReturnable<MutableComponent> cir) {
        exile$display(value, unit, cir);
    }

    private static void exile$display(double n, IDisplayUnit unit, CallbackInfoReturnable<MutableComponent> cir) {
        if (!Double.isFinite(n) || Math.abs(n) >= Long.MAX_VALUE) return; // Native infinity and missing values.
        String text;
        if (unit == DisplayUnits.JOULES || unit == DisplayUnits.FORGE_ENERGY_UNIT) text = PhysicalUnits.energy(n).show(n, 3);
        else if (unit == DisplayUnits.WATT) text = EnergyUnits.format(n * EnergyUnits.JOULES_PER_FE, "W");
        else if (unit == DisplayUnits.WATT_HOUR) text = EnergyUnits.joules(n * 3600);
        else if (unit == DisplayUnits.TEMPERATURE_KELVIN) text = PhysicalUnits.CELSIUS.show(n - 273.15, 2);
        else if (unit == DisplayUnits.TEMPERATURE_FAHRENHEIT) text = PhysicalUnits.CELSIUS.show((n - 32) / 1.8, 2);
        else if (unit == DisplayUnits.TEMPERATURE_CELCIUS) text = PhysicalUnits.CELSIUS.show(n, 2);
        else if (unit == DisplayUnits.PRESSURE_ATM) text = PhysicalUnits.ATMOSPHERES.show(n, 3);
        else if (unit == DisplayUnits.TIME_TICKS) text = PhysicalUnits.SECONDS.show(n, 2);
        else if (unit == DisplayUnits.BUCKETS) text = PhysicalUnits.fluid(Math.round(n * PhysicalUnits.MB_PER_BUCKET));
        else return;
        cir.setReturnValue(Component.literal(text));
    }
}

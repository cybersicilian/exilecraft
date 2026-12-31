package com.cybersicilian.exile_core.mixin.compat.ae2;

import appeng.client.gui.NumberEntryType;
import appeng.client.gui.implementations.EnergyLevelEmitterScreen;
import com.cybersicilian.exile.rules.units.PhysicalUnits;
import com.cybersicilian.exile_core.compat.ae2.NetworkEnergy;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Use AE2's native bidirectional entry scale for the emitter. Five network units make 1 kJ. */
@Mixin(value = EnergyLevelEmitterScreen.class, remap = false)
abstract class EnergyThresholdMixin {
    @ModifyArg(method = "<init>", index = 1, at = @At(value = "INVOKE",
            target = "Lappeng/client/gui/WidgetContainer;addNumberEntryWidget(Ljava/lang/String;Lappeng/client/gui/NumberEntryType;)Lappeng/client/gui/widgets/NumberEntryWidget;"))
    private NumberEntryType exile$kilojoules(NumberEntryType original) {
        double perKJ = 1 / (NetworkEnergy.fePerUnit() * PhysicalUnits.KILOJOULES.factor().doubleValue());
        if (perKJ <= 0 || perKJ > Integer.MAX_VALUE || perKJ != Math.rint(perKJ)) return original;
        return new NumberEntryType((int) perKJ, PhysicalUnits.KILOJOULES.symbol());
    }
}

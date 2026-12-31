package com.cybersicilian.exile_core.mixin.compat.ae2;

import appeng.client.gui.NumberEntryType;
import appeng.client.gui.widgets.NumberEntryWidget;
import com.cybersicilian.exile.rules.units.PhysicalUnits;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import java.math.BigDecimal;
import java.util.Optional;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Reject partial steps before AE2 rounds fractions up. Other numeric entries retain their usual rules. */
@Mixin(value = NumberEntryWidget.class, remap = false)
abstract class ThresholdStepsMixin {
    @Shadow private NumberEntryType type;

    @ModifyExpressionValue(method = "getLongValue", at = @At(value = "INVOKE",
            target = "Lappeng/client/gui/widgets/NumberEntryWidget;getValueInternal()Ljava/util/Optional;"))
    private Optional<BigDecimal> exile$exactSteps(Optional<BigDecimal> input) {
        if (!PhysicalUnits.KILOJOULES.symbol().equals(type.unit())) return input;
        return input.filter(value -> PhysicalUnits.validStep(value, type.amountPerUnit()));
    }
}

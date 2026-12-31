package com.cybersicilian.exile_core.mixin.compat.vitae;

import com.cybersicilian.exile_core.ui.client.RoutingEntry;
import com.cybersicilian.exile.rules.units.PhysicalUnits;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import java.util.function.Predicate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** The network transfers an amount per routing pulse. The interval changes with upgrades.
 * Keep the editable amount in kJ, including server resyncs and the applied limit, while
 * retaining the original integer in the node, sync comparison, menu, clamp and packet. */
@Pseudo
@Mixin(targets = "com.breakinblocks.neovitae.client.screen.RoutingNodeScreen", remap = false)
abstract class RoutingEnergyMixin {
    @ModifyExpressionValue(method = {"init", "updateWidgets", "commitEnergyRate"},
            at = @At(value = "INVOKE", target = "Ljava/lang/String;valueOf(I)Ljava/lang/String;"), require = 4, allow = 4)
    private String exile$kilojoules(String raw) {
        return PhysicalUnits.KILOJOULES.number(Integer.parseInt(raw));
    }

    @ModifyArg(method = {"commitEnergyRate", "energyBoxShowsSyncedValue"},
            at = @At(value = "INVOKE", target = "Ljava/lang/Integer;parseInt(Ljava/lang/String;)I"), require = 2, allow = 2)
    private String exile$nativeAmount(String entry) {
        return Integer.toString(RoutingEntry.nativeAmount(entry));
    }

    @ModifyArg(method = "init", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/EditBox;setMaxLength(I)V"))
    private int exile$allowDecimalPoint(int length) {
        return length + 1;
    }

    @ModifyArg(method = "init", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/EditBox;setFilter(Ljava/util/function/Predicate;)V"))
    private Predicate<String> exile$acceptTenths(Predicate<String> original) {
        return RoutingEntry::accepts;
    }
}

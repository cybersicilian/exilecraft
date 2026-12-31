package com.cybersicilian.exile_core.mixin.compat.oritech;

import com.cybersicilian.exile.rules.units.PhysicalUnits;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Capacity and transfer upgrades bypass the normal screen translations. */
@Pseudo
@Mixin(targets = "rearth.oritech.util.TooltipHelper", remap = false)
abstract class AddonEnergyMixin {
    @Inject(method = "getFormattedEnergyChangeTooltip", at = @At("HEAD"), cancellable = true)
    private static void exile$upgrade(long change, String label, CallbackInfoReturnable<Component> cir) {
        String value = switch (label.trim()) {
            case "RF" -> PhysicalUnits.stored(change);
            case "RF/t" -> PhysicalUnits.output(change);
            default -> null;
        };
        if (value != null) cir.setReturnValue(Component.literal((change > 0 ? "+" : "") + value).withStyle(ChatFormatting.GOLD));
    }
}

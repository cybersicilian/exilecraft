package com.cybersicilian.exile_core.mixin.compat.celestech;

import com.cybersicilian.exile_core.ui.client.MeasuredLiterals;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** The guide resolves {fe:...} and other world-specific values after loading its pages. */
@Pseudo
@Mixin(targets = "com.crist.celestech.cliente.guia.wiki.Wiki", remap = false)
abstract class WikiMeasurementsMixin {
    @ModifyReturnValue(method = "valores", at = @At("RETURN"))
    private static String exile$measure(String text) {
        return MeasuredLiterals.display(text);
    }
}

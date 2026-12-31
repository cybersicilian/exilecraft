package com.cybersicilian.exile_core.mixin.ui;

import com.cybersicilian.exile_core.ui.client.MeasuredTranslation;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.resources.language.I18n;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Some screens ask for a formatted String directly instead of a Component. */
@Mixin(I18n.class)
abstract class MeasuredStringMixin {
    @WrapOperation(method = "get", at = @At(value = "INVOKE",
            target = "Ljava/lang/String;format(Ljava/lang/String;[Ljava/lang/Object;)Ljava/lang/String;"))
    private static String exile$measure(String template, Object[] args, Operation<String> original,
                                        @Local(argsOnly = true, ordinal = 0) String key) {
        var display = MeasuredTranslation.convert(key, template, args);
        return display == null ? original.call(template, args) : original.call(display.template(), display.arguments());
    }
}

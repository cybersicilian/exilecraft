package com.cybersicilian.exile_core.mixin.compat.accessories;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A successful check never uses the name. Leave the bounds check and error path to Accessories. */
@Mixin(targets = "io.wispforest.accessories.impl.ExpandedSimpleContainer", remap = false)
abstract class SlotNameMixin {
    @ModifyExpressionValue(method = "validIndex(I)Z", require = 0, allow = 1,
            at = @At(value = "FIELD", ordinal = 0,
                    target = "Lio/wispforest/accessories/impl/ExpandedSimpleContainer;name:Ljava/lang/String;"))
    private String exile$diagnosticName(String name, @Local(index = 2) boolean valid) {
        return valid ? null : name;
    }
}

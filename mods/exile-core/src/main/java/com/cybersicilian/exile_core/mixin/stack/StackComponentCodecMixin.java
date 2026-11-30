package com.cybersicilian.exile_core.mixin.stack;

import com.cybersicilian.exile.rules.stack.StackSizes;
import net.minecraft.core.component.DataComponents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** Allows a max-stack-size component patch of 256 to survive codec validation. */
@Mixin(DataComponents.class)
abstract class StackComponentCodecMixin {
    @ModifyConstant(method = "lambda$static$1(Lnet/minecraft/core/component/DataComponentType$Builder;)Lnet/minecraft/core/component/DataComponentType$Builder;",
            constant = @Constant(intValue = 99), require = 1, allow = 1)
    private static int exile$componentLimit(int original) {
        return StackSizes.MAX;
    }
}

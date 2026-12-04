package com.cybersicilian.exile_core.mixin.stack;

import com.cybersicilian.exile.rules.stack.StackSizes;
import net.minecraft.world.Container;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** Lifts the generic container ceiling while retaining per-item and specialized slot limits. */
@Mixin(Container.class)
public interface ContainerStackMixin {
    @ModifyConstant(method = "getMaxStackSize()I", constant = @Constant(intValue = 99), require = 1, allow = 1)
    default int exile$containerLimit(int original) {
        return StackSizes.MAX;
    }
}

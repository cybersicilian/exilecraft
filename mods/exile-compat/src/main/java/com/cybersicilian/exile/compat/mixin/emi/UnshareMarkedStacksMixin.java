package com.cybersicilian.exile.compat.mixin.emi;

import com.cybersicilian.exile.compat.emi.SharedTagStacks;
import dev.emi.emi.VanillaPlugin;
import dev.emi.emi.api.stack.EmiIngredient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * EMI's damaged-tool remainders (axes, hoes and shears in the world-interaction recipes) are set on copies, not on the
 * tag stacks every recipe shares ({@link SharedTagStacks}, #1358).
 */
@Mixin(value = VanillaPlugin.class, remap = false)
public abstract class UnshareMarkedStacksMixin {
    @ModifyVariable(method = "damagedTool", at = @At("HEAD"), argsOnly = true)
    private static EmiIngredient exile_compat$ownTools(EmiIngredient tool) {
        return SharedTagStacks.unshare(tool);
    }
}

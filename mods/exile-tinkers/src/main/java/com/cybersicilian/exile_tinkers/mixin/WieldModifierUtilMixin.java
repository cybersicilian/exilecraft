package com.cybersicilian.exile_tinkers.mixin;

import com.cybersicilian.exile_core.combat.Wielding;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;

/**
 * The stack shortcut for a modifier's level reads the tool's data directly, past {@link WieldToolStackMixin}; it
 * answers 0 for a stack an underskilled wielder holds too (#2945).
 */
@Mixin(value = ModifierUtil.class, remap = false)
abstract class WieldModifierUtilMixin {
    @Inject(method = "getModifierLevel(Lnet/minecraft/world/item/ItemStack;Lslimeknights/tconstruct/library/modifiers/ModifierId;)I",
            at = @At("HEAD"), cancellable = true)
    private static void exile_tinkers$inertWhenUnderskilled(ItemStack stack, ModifierId modifier, CallbackInfoReturnable<Integer> cir) {
        if (Wielding.effectsOff(stack)) cir.setReturnValue(0);
    }
}

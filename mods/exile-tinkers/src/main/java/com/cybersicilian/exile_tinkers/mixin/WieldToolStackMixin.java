package com.cybersicilian.exile_tinkers.mixin;

import com.cybersicilian.exile_core.combat.Wielding;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import slimeknights.tconstruct.library.tools.nbt.ModifierNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/**
 * An underskilled wielder's Tinkers tool has no modifiers (#2945, design bible: a weapon above your skill "misses its
 * special effects"). Every modifier hook reads the list through {@link ToolStack#getModifiers} (the default
 * {@code getModifierList} and {@code getModifierLevel} too), so a tool viewed from the stack in a hand whose effects
 * {@link Wielding#effectsOff} reads none. Only views of that very stack: copies ({@code copyFrom}, the station's
 * working tool) keep their field null and read normally, and nothing is written, so the tool is whole once it leaves
 * the hand or the skill catches up. Stats a modifier baked into the tool at build time stay; they are numbers.
 */
@Mixin(value = ToolStack.class, remap = false)
abstract class WieldToolStackMixin {
    @Shadow
    private ItemStack stack;

    @Inject(method = "getModifiers", at = @At("HEAD"), cancellable = true)
    private void exile_tinkers$inertWhenUnderskilled(CallbackInfoReturnable<ModifierNBT> cir) {
        if (stack != null && Wielding.effectsOff(stack)) cir.setReturnValue(ModifierNBT.EMPTY);
    }
}

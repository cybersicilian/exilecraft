package com.cybersicilian.exile_core.mixin.stack;

import com.cybersicilian.exile.rules.stack.StackSizes;
import net.neoforged.neoforge.items.ComponentItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.wrapper.EntityEquipmentInvWrapper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** Replaces NeoForge's inlined generic ceiling, preserving equipment's one-item armour slots. */
@Mixin(value = {ItemStackHandler.class, ComponentItemHandler.class, EntityEquipmentInvWrapper.class}, remap = false)
abstract class ItemHandlerStackMixin {
    @ModifyConstant(method = "getSlotLimit(I)I", constant = @Constant(intValue = 99), require = 1, allow = 1)
    private int exile$handlerLimit(int original) {
        return StackSizes.MAX;
    }
}

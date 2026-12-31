package com.cybersicilian.exile.compat.mixin.filters;

import com.cybersicilian.exile.compat.filters.ScrollRules;
import com.simibubi.create.content.logistics.filter.FilterItemStack;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = FilterItemStack.class, remap = false)
public abstract class CreateScrollMixin {
    @Inject(method = "of(Lnet/minecraft/world/item/ItemStack;)Lcom/simibubi/create/content/logistics/filter/FilterItemStack;",
            at = @At("HEAD"), cancellable = true)
    private static void exile$scroll(ItemStack stack, CallbackInfoReturnable<FilterItemStack> result) {
        if (ScrollRules.configured(stack)) result.setReturnValue(new ScrollRules(stack));
    }
}

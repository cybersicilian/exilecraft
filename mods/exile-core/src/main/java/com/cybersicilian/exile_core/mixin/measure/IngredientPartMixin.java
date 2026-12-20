package com.cybersicilian.exile_core.mixin.measure;

import com.cybersicilian.exile_core.measure.Measure;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import javax.annotation.Nullable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A recipe that names a bucket of something means a whole one: a part-full bucket fills no ingredient ({@link Measure}),
 * or three thirds-empty milk buckets would bake a cake. Custom ingredients go through here too.
 */
@Mixin(Ingredient.class)
abstract class IngredientPartMixin {
    @Inject(method = "test(Lnet/minecraft/world/item/ItemStack;)Z", at = @At("HEAD"), cancellable = true)
    private void exile$wholeOnly(@Nullable ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        // Preserve the early rejection for third-party predicates. They need never see a partial container.
        if (((Ingredient) (Object) this).isCustom() && Measure.part(stack)) cir.setReturnValue(false);
    }

    @ModifyReturnValue(method = "test(Lnet/minecraft/world/item/ItemStack;)Z", at = @At("RETURN"))
    private boolean exile$wholeMatch(boolean matched, @Nullable ItemStack stack) {
        // A negative lookup is by far the common case in a catalog scan.
        return matched && (((Ingredient) (Object) this).isCustom() || !Measure.part(stack));
    }
}

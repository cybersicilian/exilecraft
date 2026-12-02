package com.cybersicilian.exile_core.mixin.stack;

import com.cybersicilian.exile_core.food.FoodMerge;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Food stacks that differ only by their stamp stack in every container (#84); see {@link FoodMerge}. */
@Mixin(ItemStack.class)
abstract class FoodStackMergeMixin {
    @Inject(method = "isSameItemSameComponents", at = @At("RETURN"), cancellable = true)
    private static void exile$sameButStamp(ItemStack a, ItemStack b, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ()) FoodMerge.sameExactly();
        else if (FoodMerge.sameButStamp(a, b)) cir.setReturnValue(true);
    }

    /** Exact matching (slot sync to the client, change checks) still sees the stamp. */
    @Inject(method = "matches", at = @At("HEAD"), cancellable = true)
    private static void exile$strictMatch(ItemStack a, ItemStack b, CallbackInfoReturnable<Boolean> cir) {
        if (a != b && a.getCount() == b.getCount() && FoodMerge.stampsDiffer(a, b)) cir.setReturnValue(false);
    }

    @Inject(method = "setCount", at = @At("HEAD"))
    private void exile$merging(int count, CallbackInfo ci) {
        FoodMerge.growing((ItemStack) (Object) this, count);
    }
}

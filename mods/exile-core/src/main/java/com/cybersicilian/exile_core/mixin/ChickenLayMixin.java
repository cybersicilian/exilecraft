package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.food.husbandry.Livestock;
import net.minecraft.world.entity.animal.Chicken;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Husbandry (#2357): a hen that has not eaten today skips her egg (no cluck, no egg) and waits a fresh vanilla laying
 * interval. The laying branch is the last thing in {@code aiStep}, so cancelling at its first call skips only the egg.
 */
@Mixin(Chicken.class)
abstract class ChickenLayMixin {
    @Inject(method = "aiStep", cancellable = true, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/animal/Chicken;playSound(Lnet/minecraft/sounds/SoundEvent;FF)V"))
    private void exile$layOnlyFed(CallbackInfo ci) {
        Chicken hen = (Chicken) (Object) this;
        if (Livestock.fed(hen)) return;
        hen.eggTime = hen.getRandom().nextInt(6000) + 6000;
        ci.cancel();
    }
}

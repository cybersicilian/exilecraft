package com.cybersicilian.exile_core.mixin.compat.incubation;

import com.cybersicilian.exile_core.food.husbandry.Livestock;
import net.minecraft.world.entity.animal.Animal;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "com.teamabnormals.incubation.common.entity.ai.goal.LayEggInNestGoal", remap = false)
abstract class FedNestMixin {
    @Shadow @Final private Animal bird;

    // Incubation tests this before starting, while walking, and immediately before placing an egg.
    @Inject(method = "canEggBeLaid", at = @At("RETURN"), cancellable = true, require = 1)
    private void exile$checkMeal(CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ() && !Livestock.mayNest(bird)) cir.setReturnValue(false);
    }
}

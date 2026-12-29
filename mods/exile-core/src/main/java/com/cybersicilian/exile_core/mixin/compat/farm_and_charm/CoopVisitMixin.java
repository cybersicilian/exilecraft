package com.cybersicilian.exile_core.mixin.compat.farm_and_charm;

import com.cybersicilian.exile_core.food.husbandry.Livestock;
import net.minecraft.world.entity.animal.Chicken;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "net.satisfy.farm_and_charm.core.entity.ai.ChickenLocateCoopGoal", remap = false)
abstract class CoopVisitMixin {
    @Shadow @Final private Chicken chicken;

    @Inject(method = "canUse", at = @At("HEAD"), cancellable = true, require = 1)
    private void exile$seekWhenDue(CallbackInfoReturnable<Boolean> cir) {
        if (!Livestock.mayVisitCoop(chicken)) cir.setReturnValue(false);
    }
}

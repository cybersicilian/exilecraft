package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.skills.Disguises;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Mob.class)
abstract class IdentityCrisisMixin {
    @Inject(method = "serverAiStep", at = @At("HEAD"), cancellable = true)
    private void exile$confused(CallbackInfo ci) {
        if (Disguises.confused((Mob) (Object) this)) ci.cancel();
    }
}

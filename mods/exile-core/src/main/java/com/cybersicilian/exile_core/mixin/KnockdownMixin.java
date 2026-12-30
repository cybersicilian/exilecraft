package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.skills.Knockdown;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Suspend decisions, leaving gravity, damage, fire and status clocks running. */
@Mixin(Mob.class)
abstract class KnockdownMixin {
    @Inject(method = "serverAiStep", at = @At("HEAD"), cancellable = true)
    private void exile$prone(CallbackInfo ci) {
        if (Knockdown.suspended((Mob)(Object)this)) ci.cancel();
    }
}

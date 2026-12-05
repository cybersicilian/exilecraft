package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.client.SprintGate;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Vanilla's hunger check gates both starting and keeping a sprint; {@link SprintGate}'s reasons join it. */
@Mixin(LocalPlayer.class)
abstract class SprintGateMixin {
    @Inject(method = "hasEnoughFoodToStartSprinting()Z", at = @At("HEAD"), cancellable = true)
    private void exile$sprintGate(CallbackInfoReturnable<Boolean> cir) {
        if (SprintGate.blocked((LocalPlayer) (Object) this)) cir.setReturnValue(false);
    }
}

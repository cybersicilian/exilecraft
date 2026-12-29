package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.client.SprintGate;
import com.cybersicilian.exile_core.client.SprintDirection;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.Minecraft;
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

    // Extend only the direction checks. Vanilla still checks food, collisions, items and blindness.
    @ModifyReturnValue(method = "hasEnoughImpulseToStartSprinting()Z", at = @At("RETURN"))
    private boolean exile$startDirection(boolean forward) {
        if (forward) return true;
        LocalPlayer p = (LocalPlayer) (Object) this;
        return SprintDirection.onFoot(p) && SprintDirection.start(p.input.forwardImpulse, p.input.leftImpulse,
                Minecraft.getInstance().options.keySprint.isDown());
    }

    @ModifyExpressionValue(method = "aiStep()V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/player/Input;hasForwardImpulse()Z"))
    private boolean exile$keepDirection(boolean forward) {
        if (forward) return true;
        LocalPlayer p = (LocalPlayer) (Object) this;
        return SprintDirection.onFoot(p) && SprintDirection.moving(p.input.forwardImpulse, p.input.leftImpulse);
    }
}

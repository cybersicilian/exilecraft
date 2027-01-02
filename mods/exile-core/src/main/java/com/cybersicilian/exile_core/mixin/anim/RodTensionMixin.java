package com.cybersicilian.exile_core.mixin.anim;

import com.cybersicilian.exile_core.anim.client.HeldRod;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A hook behind the third-person camera still pulls on the rod. */
@Pseudo
@Mixin(targets = "com.li64.tide.registries.entities.misc.fishing.TideFishingHook", remap = false)
abstract class RodTensionMixin {
    @Shadow public abstract Player getPlayerOwner();
    @Shadow public abstract float getLineTension(float partialTick);

    @Inject(method = "tickLineTension", at = @At("TAIL"))
    private void exile$load(CallbackInfo ci) {
        Player player = getPlayerOwner();
        if (player != null) HeldRod.tension(player, getLineTension(0), getLineTension(1));
    }
}

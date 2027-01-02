package com.cybersicilian.exile_core.mixin.anim;

import com.cybersicilian.exile_core.anim.client.HeldRod;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Tide owns hook physics, line colour and sag. Only its endpoint changes for the held Tinkers model. */
@Pseudo
@Mixin(targets = "com.li64.tide.registries.entities.misc.fishing.TideFishingHookRenderer", remap = false)
abstract class RodLineMixin {
    @Inject(method = "getPlayerHandPos", at = @At("HEAD"), cancellable = true)
    private void exile$guide(Player player, float swing, float partial, CallbackInfoReturnable<Vec3> result) {
        Vec3 tip = HeldRod.tip(player);
        if (tip != null) result.setReturnValue(tip);
    }
}

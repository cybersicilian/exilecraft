package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.skills.OddJobsWaveNinePerks;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "io.github.mortuusars.exposure.world.item.camera.CameraItem", remap = false)
abstract class CandidCameraMixin implements OddJobsWaveNinePerks.Camera {
    @Inject(method = "grabAttentionOfNearbyMobs", at = @At("HEAD"), cancellable = true)
    private void exile$quiet(@Coerce Object holder, ItemStack camera, CallbackInfo ci) {
        if (holder instanceof ServerPlayer p && ExileSkills.has(p,OddJobsWaveNinePerks.CANDID)) ci.cancel();
    }
}

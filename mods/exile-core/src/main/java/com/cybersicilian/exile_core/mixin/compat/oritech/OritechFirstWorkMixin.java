package com.cybersicilian.exile_core.mixin.compat.oritech;

import com.cybersicilian.exile_core.compat.MachineRuns;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The Oritech fork's recipe-less machines pay one first run, the first time they do their job (#1378,
 * {@link MachineRuns#worked}): the particle collector when a particle first hits it, the reactor controller when its
 * rods first make power (inside its server tick, so once paid the hook is one flag check per active rod stack). Only
 * vanilla types are named; applied with Oritech.
 */
@Pseudo
@Mixin(targets = {"rearth.oritech.block.entity.accelerator.ParticleCollectorBlockEntity",
        "rearth.oritech.block.entity.reactor.ReactorControllerBlockEntity"}, remap = false)
abstract class OritechFirstWorkMixin {
    @Unique private boolean exile$worked;

    @Inject(method = "onParticleCollided(I)V", at = @At("HEAD"), require = 0)
    private void exile$collected(int amount, CallbackInfo ci) {
        exile$firstWork();
    }

    @Inject(method = "serverTick", require = 0, at = @At(value = "INVOKE",
            target = "Lrearth/oritech/api/energy/containers/SimpleEnergyStorage;insertIgnoringLimit(JZ)J"))
    private void exile$powered(CallbackInfo ci) {
        exile$firstWork();
    }

    @Unique
    private void exile$firstWork() {
        if (!exile$worked) exile$worked = MachineRuns.worked((BlockEntity) (Object) this);
    }
}

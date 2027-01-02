package com.cybersicilian.exile_core.mixin.compat.oritech;

import com.cybersicilian.exile_core.compat.MachineRuns;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The Oritech fork's processing machines pay their owner's first run of each recipe (#81): {@code craftItem} is where
 * every machine (and every override, through {@code super}) finishes one, with that recipe as its running recipe
 * ({@link MachineRuns#ranCurrent}). Only vanilla types are named; applied with Oritech.
 */
@Pseudo
@Mixin(targets = "rearth.oritech.block.base.entity.MachineBlockEntity", remap = false)
abstract class OritechFirstRunMixin {
    @Inject(method = "craftItem", at = @At("RETURN"), require = 0)
    private void exile$operator(CallbackInfo ci) {
        MachineRuns.processed((BlockEntity) (Object) this);
    }

    @Inject(method = "craftItem", at = @At("HEAD"), require = 0)
    private void exile$firstRun(CallbackInfo ci) {
        MachineRuns.ranCurrent((BlockEntity) (Object) this);
    }
}

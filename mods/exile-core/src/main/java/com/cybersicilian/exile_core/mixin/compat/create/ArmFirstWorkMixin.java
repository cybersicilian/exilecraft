package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile_core.compat.MachineRuns;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A mechanical arm's first work is its first drop-off (#1378, {@link MachineRuns#worked}); then one flag check a drop. */
@Mixin(value = ArmBlockEntity.class, remap = false)
abstract class ArmFirstWorkMixin {
    @Unique private boolean exile$worked;

    @Inject(method = "depositItem", at = @At("HEAD"))
    private void exile$firstWork(CallbackInfo ci) {
        if (!exile$worked) exile$worked = MachineRuns.worked((BlockEntity) (Object) this);
    }
}

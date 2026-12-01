package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile_core.compat.MachineRuns;
import com.simibubi.create.content.kinetics.steamEngine.PoweredShaftBlockEntity;
import com.simibubi.create.content.kinetics.steamEngine.SteamEngineBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A steam engine's first work is the first tick its shaft turns (#1378, {@link MachineRuns#worked}). The tick's tail is
 * where it powers the shaft; once paid, the hook is one flag check a tick.
 */
@Mixin(value = SteamEngineBlockEntity.class, remap = false)
abstract class SteamEngineFirstWorkMixin {
    @Unique private boolean exile$worked;

    @Inject(method = "tick", at = @At("TAIL"))
    private void exile$firstWork(CallbackInfo ci) {
        if (exile$worked) return;
        SteamEngineBlockEntity self = (SteamEngineBlockEntity) (Object) this;
        if (self.getLevel() == null || self.getLevel().isClientSide) return;
        PoweredShaftBlockEntity shaft = self.getShaft();
        if (shaft != null && shaft.getSpeed() != 0) exile$worked = MachineRuns.worked(self);
    }
}

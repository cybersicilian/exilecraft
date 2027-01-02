package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile_core.progress.WorkEvidence;
import net.minecraft.server.level.ServerLevel;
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
 * where it powers the shaft; sample the shaft's cached load every two seconds for nearby witnesses.
 */
@Mixin(value = SteamEngineBlockEntity.class, remap = false)
abstract class SteamEngineFirstWorkMixin {
    @Unique private boolean exile$worked;

    @Inject(method = "tick", at = @At("TAIL"))
    private void exile$firstWork(CallbackInfo ci) {
        SteamEngineBlockEntity self = (SteamEngineBlockEntity) (Object) this;
        if (!(self.getLevel() instanceof ServerLevel level)) return;
        boolean sample = (level.getGameTime() + self.getBlockPos().hashCode()) % 40 == 0;
        if (exile$worked && !sample) return;
        PoweredShaftBlockEntity shaft = self.getShaft();
        if (shaft == null || shaft.getSpeed() == 0) return;
        if (!exile$worked) exile$worked = MachineRuns.worked(self);
        if (sample && shaft.getGeneratedSpeed() == shaft.getSpeed()
                && ((KineticLoadAccess) shaft).exile$networkLoad() > 0) {
            com.cybersicilian.exile_core.progress.OperatorCredit.completed(self);
            WorkEvidence.nearby(level, self.getBlockPos(), "steam");
        }
    }
}

package com.cybersicilian.exile_core.mixin.compat.ae2;

import appeng.blockentity.qnb.QuantumBridgeBlockEntity;
import appeng.me.cluster.implementations.QuantumCluster;
import com.cybersicilian.exile.rules.units.LaserPower;
import com.cybersicilian.exile_core.compat.ae2.BeamCharge;
import com.cybersicilian.exile_core.compat.ae2.LinkedCluster;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The quantum bridge runs on the beam, not the ME grid (#1104). Every ring block and the chamber stop asking AE2's
 * grid for their 22 AE/t idle draw; instead the link chamber draws {@link LaserPower#QUANTUM_LINK_FE_PER_TICK} from
 * its beam charge each tick it is linked. When the charge crosses that line either way, the chamber asks its cluster
 * to re-check (AE2's own {@code updateStatus} flag), so the link drops when the beam fails and forms when it returns.
 */
@Mixin(value = QuantumBridgeBlockEntity.class, remap = false)
abstract class QuantumBridgeBeamMixin {
    @Shadow private boolean updateStatus;
    @Unique private boolean exile$beamLive;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void exile$noGridDraw(CallbackInfo ci) {
        ((QuantumBridgeBlockEntity) (Object) this).getMainNode().setIdlePowerUsage(0);
    }

    @Inject(method = "serverTick()V", at = @At("HEAD"))
    private void exile$beamTick(CallbackInfo ci) {
        QuantumBridgeBlockEntity self = (QuantumBridgeBlockEntity) (Object) this;
        QuantumCluster cluster = self.getCluster();
        if (cluster == null || cluster.getCenter() != self) return;
        if (((LinkedCluster) (Object) cluster).exile$linked()) BeamCharge.drain(self, LaserPower.QUANTUM_LINK_FE_PER_TICK);
        boolean live = BeamCharge.covers(self, LaserPower.QUANTUM_LINK_FE_PER_TICK);
        if (live != exile$beamLive) {
            exile$beamLive = live;
            updateStatus = true;
        }
    }
}

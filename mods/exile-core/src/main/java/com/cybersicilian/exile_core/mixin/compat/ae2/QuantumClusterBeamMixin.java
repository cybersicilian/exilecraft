package com.cybersicilian.exile_core.mixin.compat.ae2;

import appeng.blockentity.qnb.QuantumBridgeBlockEntity;
import appeng.me.cluster.implementations.QuantumCluster;
import appeng.me.service.helpers.ConnectionWrapper;
import com.cybersicilian.exile.rules.units.LaserPower;
import com.cybersicilian.exile_core.compat.ae2.BeamCharge;
import com.cybersicilian.exile_core.compat.ae2.LinkedCluster;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A quantum bridge links only while its link chamber holds a beam charge (#1104). AE2 19.2: {@code isActive()} is what
 * {@code updateStatus} asks of both sides before it makes the cross-grid connection, so an uncharged side stays down
 * and a side that runs dry drops the link. {@link LinkedCluster} lets the chamber's tick see whether it is linked.
 */
@Mixin(value = QuantumCluster.class, remap = false)
abstract class QuantumClusterBeamMixin implements LinkedCluster {
    @Shadow private ConnectionWrapper connection;
    @Shadow private QuantumBridgeBlockEntity center;

    @Inject(method = "isActive()Z", at = @At("RETURN"), cancellable = true)
    private void exile$beamOnly(CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ() && !BeamCharge.covers(center, LaserPower.QUANTUM_LINK_FE_PER_TICK)) {
            cir.setReturnValue(false);
        }
    }

    @Override
    public boolean exile$linked() {
        return connection != null && connection.getConnection() != null;
    }
}

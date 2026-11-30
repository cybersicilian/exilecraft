package com.cybersicilian.exile_core.mixin.compat.ae2;

import appeng.api.config.Actionable;
import appeng.api.config.PowerMultiplier;
import appeng.api.networking.energy.IEnergyService;
import appeng.blockentity.spatial.SpatialIOPortBlockEntity;
import com.cybersicilian.exile.rules.units.LaserPower;
import com.cybersicilian.exile_core.compat.ae2.BeamCharge;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * A spatial transfer is paid from the port's beam charge, never the ME grid (#1104). AE2 19.2.20's transition body
 * ({@code lambda$transition$1}) asks the grid's energy service for {@code requiredPower()} AE twice: a simulate that
 * must return the whole amount, then, after the transfer, the real extraction. Both calls are answered from the beam
 * at {@link LaserPower#spatialBeamFe}: the simulate returns the full cost only when the charge covers it, and the
 * extraction drains the charge. The grid's stored AE is not touched.
 */
@Mixin(value = SpatialIOPortBlockEntity.class, remap = false)
abstract class SpatialIOPortBeamMixin {
    @WrapOperation(method = "lambda$transition$1", at = @At(value = "INVOKE",
            target = "Lappeng/api/networking/energy/IEnergyService;extractAEPower(DLappeng/api/config/Actionable;Lappeng/api/config/PowerMultiplier;)D"))
    private double exile$beamPays(IEnergyService grid, double ae, Actionable mode, PowerMultiplier multiplier,
                                  Operation<Double> original) {
        BlockEntity self = (BlockEntity) (Object) this;
        long fe = LaserPower.spatialBeamFe(ae);
        if (mode == Actionable.SIMULATE) return BeamCharge.covers(self, fe) ? ae : 0;
        BeamCharge.drain(self, fe);
        return ae;
    }
}

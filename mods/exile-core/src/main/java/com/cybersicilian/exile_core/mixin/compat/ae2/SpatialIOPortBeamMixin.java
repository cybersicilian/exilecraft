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
 *
 * <p>The transition body is a synthetic lambda whose number javac picks ({@code $1} in 19.2.20), so the target is a
 * regex on the name ({@code lambda$transition$N} for any N) and the descriptor of its captured arguments, not the
 * literal name: an AE2 update that renumbers it still matches (#1248). {@code require = 2} wants both calls; if an
 * update moves the payment elsewhere, the game fails at load with the compat config's error instead of quietly
 * letting the grid pay. {@code Ae2BeamGameTest#spatialTransferRunsOnTheBeam} runs a real transfer through it.
 */
@Mixin(value = SpatialIOPortBlockEntity.class, remap = false)
abstract class SpatialIOPortBeamMixin {
    /** The transition lambda by name pattern and captured arguments (cell, stack, level, grid, node). */
    private static final String TRANSITION = "name=/^lambda\\$transition\\$\\d+$/ "
            + "desc=/^\\(Lappeng\\/api\\/implementations\\/items\\/ISpatialStorageCell;.*Lappeng\\/api\\/networking\\/IGridNode;\\)V$/";

    @WrapOperation(method = TRANSITION, require = 2, allow = 2, at = @At(value = "INVOKE",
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

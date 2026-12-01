package com.cybersicilian.exile_core.mixin.compat.ae2;

import appeng.api.networking.IGridNode;
import appeng.api.networking.ticking.TickRateModulation;
import appeng.blockentity.crafting.MolecularAssemblerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A wiring signal stops AE2's molecular assembler, as one stops the mechanical crafters it replaces (design call 6,
 * #1355). AE2 19.2.20 gives it no redstone control (speed cards only), so its grid tick does nothing while the block
 * has a neighbour signal: no progress, no crafting power drawn, nothing pushed out. It answers {@code SAME} rather than
 * {@code SLEEP}, so the grid keeps asking each tick and the craft goes on the tick the signal drops, with no
 * neighbour-change hook to wake it. An assembler with no work is asleep already and costs nothing.
 */
@Mixin(value = MolecularAssemblerBlockEntity.class, remap = false)
abstract class AssemblerSignalStopMixin {
    @Inject(method = "tickingRequest", at = @At("HEAD"), cancellable = true)
    private void exile$stopOnSignal(IGridNode node, int ticksSinceLastCall, CallbackInfoReturnable<TickRateModulation> cir) {
        BlockEntity self = (BlockEntity) (Object) this;
        var level = self.getLevel();
        if (level != null && level.hasNeighborSignal(self.getBlockPos())) cir.setReturnValue(TickRateModulation.SAME);
    }
}

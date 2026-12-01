package com.cybersicilian.exile_core.mixin.compat.ae2;

import appeng.api.networking.IGridNode;
import appeng.api.networking.ticking.TickRateModulation;
import appeng.blockentity.crafting.MolecularAssemblerBlockEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A redstone signal stops AE2's molecular assembler, as one stops the mechanical crafters it replaces (#1355, design
 * call 6 of {@code docs/progression/design-calls-power-tiers.md}). AE2 19.2.20 gives it speed cards only and never
 * reads a signal. While {@code hasNeighborSignal} holds, its tick does nothing (no progress, no push-out) and asks to be
 * ticked again ({@code IDLE}, which for the assembler's 1..1 request is the next tick), so it resumes the tick the
 * signal drops with no neighbour hook. An assembler with no work still sleeps as AE2 decides; it is not kept awake.
 */
@Mixin(value = MolecularAssemblerBlockEntity.class, remap = false)
abstract class AssemblerStopSignalMixin {
    @Inject(method = "tickingRequest", at = @At("HEAD"), cancellable = true)
    private void exile$stopOnSignal(IGridNode node, int ticksSinceLastCall,
                                    CallbackInfoReturnable<TickRateModulation> cir) {
        BlockEntity self = (BlockEntity) (Object) this;
        Level level = self.getLevel();
        if (level != null && level.hasNeighborSignal(self.getBlockPos())) cir.setReturnValue(TickRateModulation.IDLE);
    }
}

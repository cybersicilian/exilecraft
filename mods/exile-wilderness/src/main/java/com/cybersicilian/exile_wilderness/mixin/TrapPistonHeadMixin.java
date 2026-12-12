package com.cybersicilian.exile_wilderness.mixin;

import com.cybersicilian.exile_wilderness.block.trap.RamTrapBlock;
import net.minecraft.world.level.block.piston.PistonHeadBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A piston head stays on its base only when the base is vanilla's piston or sticky piston; let a ram trap (#1878) be its
 * base too, so the head a ram pushes out stays put and goes when the ram is broken, as with a piston.
 */
@Mixin(PistonHeadBlock.class)
abstract class TrapPistonHeadMixin {
    @Inject(method = "isFittingBase", at = @At("HEAD"), cancellable = true)
    private void exile_wilderness$ramTrapBase(BlockState head, BlockState base, CallbackInfoReturnable<Boolean> cir) {
        if (base.getBlock() instanceof RamTrapBlock ram) {
            cir.setReturnValue(ram.fits(head, base));
        }
    }
}

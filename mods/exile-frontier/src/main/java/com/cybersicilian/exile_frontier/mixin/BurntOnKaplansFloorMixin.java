package com.cybersicilian.exile_frontier.mixin;

import com.cybersicilian.exile_frontier.boss.kaplan.KaplanKiln;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The Burnt mod takes nothing on Kaplan's fight floor while his fight is on (docs/bosses/23-kaplan.md § Resonance
 * modes; #1942; not compiled). Burnt never burns through {@code FireBlock.tick}, so {@link FireBlockMixin} does not
 * hold it: it swaps a fire set on wood for its own {@code burnt:firestarter} and chars the wood by plain
 * {@code setBlock} calls to its own blocks. Those are refused on the floor ({@link KaplanKiln#keptFromBurnt}), so the
 * Dissonant Kiln's fires stay real fire and the oak Span stands. Targets vanilla's {@code Level}, so it needs no Burnt
 * jar; with no Kaplan fighting it is one empty-map check. {@code require = 0}: without the hook the fight is as it
 * was before, and the Kiln's own GameTest says so.
 */
@Mixin(Level.class)
public abstract class BurntOnKaplansFloorMixin {
    @Inject(method = "setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z",
            at = @At("HEAD"), cancellable = true, require = 0)
    private void exileFrontier$keptFromBurnt(BlockPos pos, BlockState next, int flags, int recursionLeft,
            CallbackInfoReturnable<Boolean> cir) {
        if (KaplanKiln.keptFromBurnt((Level) (Object) this, pos, next)) cir.setReturnValue(false);
    }
}

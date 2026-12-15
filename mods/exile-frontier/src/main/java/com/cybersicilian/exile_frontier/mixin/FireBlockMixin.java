package com.cybersicilian.exile_frontier.mixin;

import com.cybersicilian.exile_frontier.boss.kaplan.KaplanKiln;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Kaplan's Span is fireproof while his fight is on (docs/bosses/23-kaplan.md § Resonance modes; #1942, Ian
 * 2026-12-13; not compiled): a fire on his fight floor does not tick, so it neither spreads, burns the oak under it
 * nor burns out, and the Dissonant Kiln's fires stand until a player beats them out. The tick is asked again so the
 * fire takes up its own life when the fight ends. {@code require = 0}: should the hook not apply, {@link KaplanKiln}
 * sees that no fire asked and stays dark.
 */
@Mixin(FireBlock.class)
public abstract class FireBlockMixin {
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true, require = 0)
    private void exileFrontier$heldOnKaplansFloor(BlockState state, ServerLevel level, BlockPos pos, RandomSource random,
            CallbackInfo ci) {
        if (!KaplanKiln.fireproof(level, pos)) return;
        level.scheduleTick(pos, (Block) (Object) this, 30 + random.nextInt(10));
        ci.cancel();
    }
}

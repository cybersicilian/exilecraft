package com.cybersicilian.exile_wilderness.mixin;

import com.cybersicilian.exile_wilderness.world.sky.SkyBand;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Tells the shared band ({@link SkyBand}) of every block a loaded chunk changes, whatever changed it: a hand, a
 * piston, an explosion, a machine. Outside the band it costs one height check.
 */
@Mixin(LevelChunk.class)
abstract class SkyBandMixin {
    @ModifyExpressionValue(method = "setBlockState", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/chunk/"
            + "LevelChunkSection;setBlockState(IIILnet/minecraft/world/level/block/state/BlockState;)Lnet/minecraft/world/level/block/state/BlockState;"))
    private BlockState exile$shareBand(BlockState was, @Local(argsOnly = true) BlockPos pos, @Local(argsOnly = true) BlockState now) {
        if (was != now) {
            SkyBand.changed(((LevelChunk) (Object) this).getLevel(), pos, was);
        }
        return was;
    }
}

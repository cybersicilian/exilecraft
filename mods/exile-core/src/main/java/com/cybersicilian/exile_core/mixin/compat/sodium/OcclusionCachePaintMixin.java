package com.cybersicilian.exile_core.mixin.compat.sodium;

import com.cybersicilian.exile_core.paint.client.PaintView;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.pipeline.BlockOcclusionCache;
import net.caffeinemc.mods.sodium.client.world.LevelSlice;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A face next to a hidden Ghost block is drawn in Sodium's mesher (#1554), as {@code mixin/paint/BlockFaceCullPaintMixin} does in vanilla's. */
@Mixin(BlockOcclusionCache.class)
abstract class OcclusionCachePaintMixin {
    @ModifyReturnValue(method = "shouldDrawSide", at = @At("RETURN"))
    private boolean exile$ghostUncovers(boolean draw, @Local(argsOnly = true) BlockGetter view, @Local(argsOnly = true) BlockPos pos,
                                        @Local(argsOnly = true) Direction facing) {
        return draw || view instanceof LevelSlice && PaintView.hiddenAt(BlockPos.offset(pos.asLong(), facing));
    }
}

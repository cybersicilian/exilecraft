package com.cybersicilian.exile_core.mixin.paint;

import com.cybersicilian.exile_core.paint.client.PaintView;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.renderer.chunk.RenderChunkRegion;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * A face next to a hidden Ghost block is drawn in the vanilla mesher (#1554): the Ghost is not drawn, so the face it
 * would cover must be, or the world shows a hole. After vanilla's own occlusion cache, which knows states, not places.
 */
@Mixin(Block.class)
abstract class BlockFaceCullPaintMixin {
    @ModifyReturnValue(method = "shouldRenderFace", at = @At("RETURN"))
    private static boolean exile$ghostUncovers(boolean draw, @Local(argsOnly = true) BlockGetter level,
                                               @Local(argsOnly = true, ordinal = 1) BlockPos neighbour) {
        return draw || level instanceof RenderChunkRegion && PaintView.hiddenAt(neighbour.asLong());
    }
}

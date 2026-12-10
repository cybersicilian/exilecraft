package com.cybersicilian.exile_core.mixin.compat.iris;

import com.cybersicilian.exile_core.paint.Paint;
import com.cybersicilian.exile_core.paint.client.PaintMesher;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.pipeline.BlockRenderer;
import net.caffeinemc.mods.sodium.client.render.frapi.mesh.MutableQuadViewImpl;
import net.irisshaders.iris.shaderpack.materialmap.WorldRenderingSettings;
import net.irisshaders.iris.vertices.sodium.terrain.VertexEncoderInterface;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Glow Coat paint as true emission in shader packs (#1596, docs/dyes.md § Paint). Iris writes a per-vertex block id
 * (a pack's {@code mc_Entity.x}) inside Sodium's {@code bufferQuad}, from the block's state or from an id set through
 * its {@link VertexEncoderInterface#overrideBlock}. Each quad of a glow-coated block is handed over with the block's own
 * id plus {@link #GLOW_ID}, so a pack keeps the block's material and also knows it glows: Exile Lantern splits the two
 * ({@code MAT_PAINT_GLOW}, {@code terrainMat} in its {@code lib/common.glsl}) and lights the block like glowstone. A pack
 * that does not know the flag sees an unknown id and draws the block plain, still at full lamplight. The override is
 * set per quad (Iris sets its own per face, for a block's appearance) and cleared when the block is done. Applied only
 * with Iris ({@code CompatMixinPlugin}); the paint comes from {@code compat.sodium.BlockRendererPaintMixin}.
 */
@Mixin(BlockRenderer.class)
abstract class BlockRendererGlowMixin {
    /** Added to a glow-coated block's id; Exile Lantern's {@code MAT_PAINT_GLOW}. Above every id a pack assigns. */
    @Unique private static final int GLOW_ID = 20000;

    @Unique private BlockState exile$state;
    @Unique private boolean exile$overridden;

    @Inject(method = "renderModel", at = @At("HEAD"))
    private void exile$block(BakedModel model, BlockState state, BlockPos pos, BlockPos origin, CallbackInfo ci) {
        exile$state = state;
    }

    @ModifyArg(method = "processQuad", at = @At(value = "INVOKE", target = "Lnet/caffeinemc/mods/sodium/client/render/chunk/compile/"
            + "pipeline/BlockRenderer;bufferQuad(Lnet/caffeinemc/mods/sodium/client/render/frapi/mesh/MutableQuadViewImpl;[F"
            + "Lnet/caffeinemc/mods/sodium/client/render/chunk/terrain/material/Material;)V"), index = 0)
    private MutableQuadViewImpl exile$markGlow(MutableQuadViewImpl quad) {
        if (!Paint.glow(((PaintMesher) (Object) this).exile$paint())) return quad;
        Object2IntMap<BlockState> ids = WorldRenderingSettings.INSTANCE.getBlockStateIds();
        if (ids == null) return quad; // no shader pack loaded
        int own = Math.max(ids.getOrDefault(exile$state, -1), 0);
        ((VertexEncoderInterface) (Object) this).overrideBlock(GLOW_ID + own);
        exile$overridden = true;
        return quad;
    }

    @Inject(method = "renderModel", at = @At("RETURN"))
    private void exile$done(BakedModel model, BlockState state, BlockPos pos, BlockPos origin, CallbackInfo ci) {
        if (!exile$overridden) return;
        ((VertexEncoderInterface) (Object) this).restoreBlock();
        exile$overridden = false;
    }
}

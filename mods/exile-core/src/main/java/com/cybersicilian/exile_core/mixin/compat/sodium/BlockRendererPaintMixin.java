package com.cybersicilian.exile_core.mixin.compat.sodium;

import com.cybersicilian.exile_core.paint.Paint;
import com.cybersicilian.exile_core.paint.client.PaintMesher;
import com.cybersicilian.exile_core.paint.client.PaintView;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.pipeline.BlockRenderer;
import net.caffeinemc.mods.sodium.client.render.frapi.mesh.MutableQuadViewImpl;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Paint in Sodium's mesher (#1554). Sodium 0.8 emits every block's quads through {@code processQuad}, which colours
 * and lights each quad and then hands it to {@code bufferQuad}; the tint and the Glow Coat's light go on there, after
 * the model and Sodium's own colour providers, before the vertices are written (Iris's per-vertex data is written
 * inside {@code bufferQuad}, so it is untouched). The paint is looked up once per block in {@code renderModel}, and not
 * at all in a section with none (one set lookup per section). The paint is also read, as {@link PaintMesher}, by
 * {@code compat.iris.BlockRendererGlowMixin}, which marks a Glow Coat's quads for shader packs (#1596).
 */
@Mixin(BlockRenderer.class)
abstract class BlockRendererPaintMixin implements PaintMesher {
    @Unique private int exile$paint;
    @Unique private long exile$section = Long.MIN_VALUE;
    @Unique private boolean exile$sectionPainted;

    @Override
    public int exile$paint() { return exile$paint; }

    @Inject(method = "prepare", at = @At("HEAD"))
    private void exile$newTask(CallbackInfo ci) {
        exile$section = Long.MIN_VALUE;
    }

    @Inject(method = "renderModel", at = @At("HEAD"))
    private void exile$lookUp(BakedModel model, BlockState state, BlockPos pos, BlockPos origin, CallbackInfo ci) {
        exile$paint = Paint.NONE;
        if (!PaintView.any()) return;
        long section = SectionPos.blockToSection(pos.asLong());
        if (section != exile$section) {
            exile$section = section;
            exile$sectionPainted = PaintView.sectionPainted(section);
        }
        if (exile$sectionPainted) exile$paint = PaintView.at(pos);
    }

    @ModifyArg(method = "processQuad", at = @At(value = "INVOKE", target = "Lnet/caffeinemc/mods/sodium/client/render/chunk/compile/"
            + "pipeline/BlockRenderer;bufferQuad(Lnet/caffeinemc/mods/sodium/client/render/frapi/mesh/MutableQuadViewImpl;[F"
            + "Lnet/caffeinemc/mods/sodium/client/render/chunk/terrain/material/Material;)V"), index = 0)
    private MutableQuadViewImpl exile$tint(MutableQuadViewImpl quad) {
        int paint = exile$paint;
        if (paint == Paint.NONE) return quad;
        for (int i = 0; i < 4; i++) {
            quad.color(i, Paint.tint(quad.color(i), paint));
            if (Paint.glow(paint)) quad.lightmap(i, Paint.FULL_BRIGHT);
        }
        return quad;
    }
}

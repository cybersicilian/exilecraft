package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile_core.paint.client.PaintFlywheel;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.contraptions.render.ContraptionVisual;
import dev.engine_room.flywheel.api.visual.BlockEntityVisual;
import dev.engine_room.flywheel.api.visualization.BlockEntityVisualizer;
import dev.engine_room.flywheel.api.visualization.VisualizationContext;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * With Flywheel on, a block entity riding a contraption is drawn as instances the contraption's visual makes itself,
 * not through Flywheel's storage ({@code VisualStoragePaintMixin}), so its paint goes on here as each is made (#1597).
 * The block entity's level is the contraption's render copy, which carries the paint. Client only; applied only with
 * Create loaded.
 */
@Mixin(value = ContraptionVisual.class, remap = false)
abstract class ContraptionVisualPaintMixin {
    private static final String CREATE_VISUAL = "Ldev/engine_room/flywheel/api/visualization/BlockEntityVisualizer;createVisual("
            + "Ldev/engine_room/flywheel/api/visualization/VisualizationContext;Lnet/minecraft/world/level/block/entity/BlockEntity;F)"
            + "Ldev/engine_room/flywheel/api/visual/BlockEntityVisual;";

    @WrapOperation(method = "setupVisualizer", at = @At(value = "INVOKE", target = CREATE_VISUAL))
    private BlockEntityVisual<?> exile$paint(BlockEntityVisualizer<BlockEntity> visualizer, VisualizationContext ctx, BlockEntity be,
                                             float partialTick, Operation<BlockEntityVisual<?>> original) {
        BlockEntityVisual<?> visual = original.call(visualizer, ctx, be, partialTick);
        PaintFlywheel.apply(visual, be);
        return visual;
    }
}

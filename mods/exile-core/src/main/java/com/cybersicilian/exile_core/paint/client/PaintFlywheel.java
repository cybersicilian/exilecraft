package com.cybersicilian.exile_core.paint.client;

import dev.engine_room.flywheel.api.visual.BlockEntityVisual;
import dev.engine_room.flywheel.api.visual.Visual;
import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Paint on Flywheel's block entity visuals (Create's shafts, cogs, belts and every other part drawn as instances when
 * the Flywheel backend is on). A visual lists all its instances for the block-breaking overlay
 * ({@code collectCrumblingInstances}); paint goes on each the same way. Called when a visual is made and when it is
 * updated ({@code mixin/compat/flywheel}), and when a contraption makes one for a block entity riding it
 * ({@code mixin/compat/create/ContraptionVisualPaintMixin}, #1597); only loaded when Flywheel is.
 */
public final class PaintFlywheel {
    private PaintFlywheel() {}

    public static void apply(Visual visual, BlockEntity be) {
        if (!(visual instanceof BlockEntityVisual<?> v) || !PaintView.touched() && !(be.getLevel() instanceof PaintedLevel)) return;
        int paint = PaintView.at(be);
        int light = be.getLevel() == null ? 0 : LevelRenderer.getLightColor(be.getLevel(), be.getBlockPos());
        v.collectCrumblingInstances(i -> {
            if (i instanceof PaintableInstance p) p.exile$paint(paint, light);
        });
    }

    /** A paint change: the visual updates, and {@link #apply} runs after it. */
    static void refresh(Level level, BlockPos pos) {
        BlockEntity be = level.getBlockEntity(pos);
        VisualizationManager manager = be == null ? null : VisualizationManager.get(level);
        if (manager != null) manager.blockEntities().queueUpdate(be);
    }
}

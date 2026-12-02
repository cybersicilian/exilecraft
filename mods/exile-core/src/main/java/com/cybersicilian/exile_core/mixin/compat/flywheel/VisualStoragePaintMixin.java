package com.cybersicilian.exile_core.mixin.compat.flywheel;

import com.cybersicilian.exile_core.paint.client.PaintFlywheel;
import com.cybersicilian.exile_core.paint.client.PaintView;
import dev.engine_room.flywheel.api.visual.Visual;
import dev.engine_room.flywheel.api.visualization.VisualizationContext;
import dev.engine_room.flywheel.impl.visualization.storage.Storage;
import java.util.Map;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Paint reaches every Flywheel block entity visual, of any mod (#1554): when Flywheel makes one (first sight), remakes
 * them all (a backend change) and updates one (a paint change queues that update, {@code PaintFlywheel.refresh}).
 * After setup, so the visual's first relight has already run and the Glow Coat's light holds.
 */
@Mixin(Storage.class)
abstract class VisualStoragePaintMixin<T> {
    @Shadow @Final private Map<T, Visual> visuals;

    @Inject(method = "add", at = @At("TAIL"))
    private void exile$paintNew(VisualizationContext ctx, T obj, float partialTick, CallbackInfo ci) {
        exile$paint(obj, visuals.get(obj));
    }

    @Inject(method = "update", at = @At("TAIL"))
    private void exile$repaint(T obj, float partialTick, CallbackInfo ci) {
        exile$paint(obj, visuals.get(obj));
    }

    @Inject(method = "recreateAll", at = @At("TAIL"))
    private void exile$repaintAll(VisualizationContext ctx, float partialTick, CallbackInfo ci) {
        if (PaintView.touched()) visuals.forEach((obj, visual) -> exile$paint(obj, visual));
    }

    @Unique
    private void exile$paint(T obj, Visual visual) {
        if (visual != null && obj instanceof BlockEntity be) PaintFlywheel.apply(visual, be);
    }
}

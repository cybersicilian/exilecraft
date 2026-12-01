package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile_core.paint.client.PaintView;
import com.cybersicilian.exile_core.paint.client.PaintedLevel;
import com.simibubi.create.foundation.utility.worldWrappers.WrappedBlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/**
 * Create's wrappers over a level pass paint through (#1555): with Flywheel on, a contraption's mesh is built over a
 * wrapper of its render copy ({@code ContraptionVisual}), so the wrapper answers with what it wraps.
 */
@Mixin(value = WrappedBlockAndTintGetter.class, remap = false)
abstract class WrappedGetterPaintMixin implements PaintedLevel {
    @Shadow @Final protected BlockAndTintGetter wrapped;

    @Override
    public int exile$paintAt(BlockPos pos) {
        return PaintView.in(wrapped, pos);
    }
}

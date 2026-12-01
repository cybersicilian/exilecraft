package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile_core.paint.Paint;
import com.cybersicilian.exile_core.paint.client.PaintedLevel;
import com.simibubi.create.foundation.virtualWorld.VirtualRenderWorld;
import it.unimi.dsi.fastutil.longs.Long2IntMap;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** Create's render copy of a contraption's blocks carries their paint (#1555; {@code ContraptionRenderPaintMixin} hands it over). */
@Mixin(value = VirtualRenderWorld.class, remap = false)
abstract class VirtualRenderWorldPaintMixin implements PaintedLevel {
    @Unique private Long2IntMap exile$paint;

    @Override
    public int exile$paintAt(BlockPos pos) {
        Long2IntMap p = exile$paint;
        return p == null || p.isEmpty() ? Paint.NONE : p.get(pos.asLong());
    }

    @Override
    public void exile$usePaint(Long2IntMap paint) { exile$paint = paint; }
}

package com.cybersicilian.exile_core.mixin.compat.ferritecore;

import com.cybersicilian.exile_core.client.perf.ShapeCaches;
import java.util.Arrays;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/** Compare every field. Two geometrically equal shapes can still have different behavior. */
@Mixin(targets = "net.minecraft.world.level.block.state.BlockBehaviour$BlockStateBase$Cache", remap = false)
abstract class ShapeRowMixin implements ShapeCaches.Row {
    @Shadow @Final protected boolean solidRender;
    @Shadow @Final boolean propagatesSkylightDown;
    @Shadow @Final int lightBlock;
    @Shadow @Final VoxelShape[] occlusionShapes;
    @Shadow @Final protected VoxelShape collisionShape;
    @Shadow @Final protected boolean largeCollisionShape;
    @Shadow @Final private boolean[] faceSturdy;
    @Shadow @Final protected boolean isCollisionShapeFullBlock;

    @Override public int exile$shapeHash() {
        int hash = 31 * System.identityHashCode(collisionShape) + lightBlock;
        hash = 31 * hash + Arrays.hashCode(faceSturdy);
        if (occlusionShapes != null)
            for (var side : occlusionShapes) hash = 31 * hash + System.identityHashCode(side);
        int flags = (solidRender ? 1 : 0) | (propagatesSkylightDown ? 2 : 0)
                | (largeCollisionShape ? 4 : 0) | (isCollisionShapeFullBlock ? 8 : 0);
        return (hash ^ (hash >>> 16)) + flags;
    }

    @Override public boolean exile$sameShape(ShapeCaches.Row row) {
        var other = (ShapeRowMixin) row;
        if (collisionShape != other.collisionShape || lightBlock != other.lightBlock
                || solidRender != other.solidRender || propagatesSkylightDown != other.propagatesSkylightDown
                || largeCollisionShape != other.largeCollisionShape
                || isCollisionShapeFullBlock != other.isCollisionShapeFullBlock
                || !Arrays.equals(faceSturdy, other.faceSturdy)) return false;
        var sides = other.occlusionShapes;
        if (occlusionShapes == sides) return true;
        if (occlusionShapes == null || sides == null || occlusionShapes.length != sides.length) return false;
        for (int i = 0; i < sides.length; i++) if (occlusionShapes[i] != sides[i]) return false;
        return true;
    }
}

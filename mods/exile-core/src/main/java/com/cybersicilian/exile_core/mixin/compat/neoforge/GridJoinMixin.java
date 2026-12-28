package com.cybersicilian.exile_core.mixin.compat.neoforge;

import com.cybersicilian.exile_core.client.perf.GridJoin;
import java.util.BitSet;
import net.minecraft.world.phys.shapes.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = BitSetDiscreteVoxelShape.class, remap = false)
abstract class GridJoinMixin implements GridJoin.Output {
    @Shadow @Final private BitSet storage;
    @Shadow protected abstract int getIndex(int x, int y, int z);
    @Shadow private int xMin, yMin, zMin, xMax, yMax, zMax;

    @Override public void exile$setCell(int x, int y, int z) {
        storage.set(getIndex(x, y, z));
    }

    @Override public void exile$setBounds(int x0, int y0, int z0, int x1, int y1, int z1) {
        xMin = x0;
        yMin = y0;
        zMin = z0;
        xMax = x1;
        yMax = y1;
        zMax = z1;
    }

    @Inject(method = "join", at = @At("HEAD"), cancellable = true, require = 0, allow = 1)
    private static void exile$join(DiscreteVoxelShape a, DiscreteVoxelShape b, @Coerce Object x,
            @Coerce Object y, @Coerce Object z, BooleanOp op, CallbackInfoReturnable<BitSetDiscreteVoxelShape> cir) {
        if (GridJoin.supported(x) && GridJoin.supported(y) && GridJoin.supported(z))
            cir.setReturnValue(GridJoin.join(a,b,(GridJoin.Axis)x,(GridJoin.Axis)y,(GridJoin.Axis)z,op));
    }
}

package com.cybersicilian.exile_core.mixin.compat.voltaic;

import com.cybersicilian.exile_core.client.perf.QuarterTurn;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.shapes.ArrayVoxelShape;
import net.minecraft.world.phys.shapes.CubeVoxelShape;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import voltaic.common.block.voxelshapes.VoxelShapeProvider;

@Mixin(value = VoxelShapeProvider.class, remap = false)
abstract class VoltaicTurnsMixin {
    // Voltaic 1.2.2 builds a half turn from two quarter turns and a left turn
    // from three. Keep the intermediate quarter turns in order.
    @Inject(method = "createShapes", at = @At("HEAD"), cancellable = true, require = 0, allow = 1)
    private static void exile$turns(VoxelShape source, Direction start, CallbackInfoReturnable<VoxelShape[]> ci) {
        if (source == null || start == null || !start.getAxis().isHorizontal()) return;
        if (source.getClass() != ArrayVoxelShape.class && source.getClass() != CubeVoxelShape.class) return;
        var directions = VoxelShapeProvider.HORIZONTAL_DIRECTIONS;
        if (directions.length != 4 || directions[0] != Direction.NORTH || directions[1] != Direction.SOUTH
                || directions[2] != Direction.WEST || directions[3] != Direction.EAST) return;
        boolean batch = Boolean.getBoolean("exilecraft.optimize.voltaicBatches");
        var result = new VoxelShape[6];
        result[start.ordinal()] = source;
        for (int turn = 1; turn <= 3; turn++) {
            Direction next = start.getClockWise();
            var batched = batch ? QuarterTurn.tryTurn(source) : null;
            source = batched != null ? batched : VoxelShapeProvider.rotateShape(start, next, source);
            result[next.ordinal()] = source;
            start = next;
        }
        ci.setReturnValue(result);
    }
}

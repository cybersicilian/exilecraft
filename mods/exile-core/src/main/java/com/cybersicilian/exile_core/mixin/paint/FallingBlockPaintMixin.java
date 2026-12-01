package com.cybersicilian.exile_core.mixin.paint;

import com.cybersicilian.exile_core.paint.PaintCarry;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * A falling block carries its paint (#1555): the entity takes it before the block leaves its place, keeps it in its
 * {@code exile_core:falling_paint} attachment (saved, and sent to who sees it so it is drawn painted as it falls), and
 * puts it back on the block where it lands.
 */
@Mixin(FallingBlockEntity.class)
abstract class FallingBlockPaintMixin {
    private static final String SET_BLOCK = "Lnet/minecraft/world/level/Level;setBlock(Lnet/minecraft/core/BlockPos;"
            + "Lnet/minecraft/world/level/block/state/BlockState;I)Z";

    @WrapOperation(method = "fall", at = @At(value = "INVOKE", target = SET_BLOCK))
    private static boolean exile$pickUp(Level level, BlockPos pos, BlockState replacement, int flags, Operation<Boolean> original,
                                        @Local FallingBlockEntity entity) {
        PaintCarry.fall(level, pos, entity);
        return original.call(level, pos, replacement, flags);
    }

    @ModifyExpressionValue(method = "tick", at = @At(value = "INVOKE", target = SET_BLOCK))
    private boolean exile$putDown(boolean placed, @Local BlockPos at) {
        if (placed) PaintCarry.landed((FallingBlockEntity) (Object) this, at);
        return placed;
    }
}

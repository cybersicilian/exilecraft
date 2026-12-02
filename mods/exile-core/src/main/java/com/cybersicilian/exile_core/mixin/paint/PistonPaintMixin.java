package com.cybersicilian.exile_core.mixin.paint;

import com.cybersicilian.exile_core.paint.PaintCarry;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import it.unimi.dsi.fastutil.longs.Long2IntMap;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * A piston carries paint (#1555): the paint of every block it moves is picked up before anything moves, and each block
 * that becomes a moving piston at its new place takes its own paint there (the extending head takes none). The moving
 * piston is drawn by its block entity renderer, which paint reaches, and the paint stays when it settles
 * ({@code Paints.blockChanged}).
 */
@Mixin(PistonBaseBlock.class)
abstract class PistonPaintMixin {
    @ModifyExpressionValue(method = "moveBlocks", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/piston/PistonStructureResolver;getToPush()Ljava/util/List;"))
    private List<BlockPos> exile$pickUp(List<BlockPos> moving, @Local(argsOnly = true) Level level,
                                        @Share("paint") LocalRef<Long2IntMap> paint) {
        paint.set(PaintCarry.pickUp(level, moving));
        return moving;
    }

    @WrapOperation(method = "moveBlocks", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/piston/"
            + "MovingPistonBlock;newMovingBlockEntity(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;"
            + "Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/Direction;ZZ)Lnet/minecraft/world/level/block/entity/BlockEntity;"))
    private BlockEntity exile$putDown(BlockPos to, BlockState moving, BlockState moved, Direction facing, boolean extending, boolean source,
                                      Operation<BlockEntity> original, @Local(argsOnly = true) Level level,
                                      @Share("paint") LocalRef<Long2IntMap> paint) {
        if (paint.get() != null) PaintCarry.moving(level, paint.get(), to, facing, extending, source);
        return original.call(to, moving, moved, facing, extending, source);
    }
}

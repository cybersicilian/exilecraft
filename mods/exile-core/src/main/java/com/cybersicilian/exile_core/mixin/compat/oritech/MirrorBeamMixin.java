package com.cybersicilian.exile_core.mixin.compat.oritech;

import com.cybersicilian.exile_core.compat.laser.DirectBeams;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.llamalad7.mixinextras.sugar.Local;
import com.cybersicilian.exile_core.multiblock.form.FrameOptics;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

/** The reference fork resolves mirrors and item interception before its block action.
 * Use the exact same path. The arm still pays its own configured wire cost once. */
@Pseudo
@Mixin(targets = "rearth.oritech.block.entity.interaction.LaserArmBlockEntity", remap = false)
abstract class MirrorBeamMixin implements DirectBeams.ReflectedEmitter {
    @Shadow public Vec3 laserHead;
    @Shadow @Final private int range;
    @Shadow public abstract boolean canPassThrough(BlockState state, BlockPos at);
    @Shadow public abstract int energyRequiredToFire();
    @Shadow public abstract BlockPos getCurrentTarget();

    @Override public Vec3 exile$beamOrigin() { return laserHead; }
    @Override public int exile$beamRange() { return range; }

    @ModifyExpressionValue(method = "fireAtBlocks", require = 1, allow = 1, at = @At(value = "INVOKE", target =
            "Lrearth/oritech/api/laser/LaserBeams;points(Lnet/minecraft/world/level/Level;" +
            "Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/core/BlockPos;" +
            "Lrearth/oritech/api/laser/LaserBeams$Path;I)Ljava/util/List;"))
    private List<Vec3> exile$capturePath(List<Vec3> points, @Share("exile$ray") LocalRef<List<Vec3>> ray) {
        ray.set(points);
        return points;
    }

    @WrapOperation(method = "fireAtBlocks", require = 1, allow = 1, at = @At(value = "INVOKE", target =
            "Lrearth/oritech/block/behavior/LaserArmBlockBehavior;fireAtBlock(Lnet/minecraft/world/level/Level;" +
            "Lrearth/oritech/block/entity/interaction/LaserArmBlockEntity;Lnet/minecraft/world/level/block/Block;" +
            "Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;" +
            "Lnet/minecraft/world/level/block/entity/BlockEntity;)Z"))
    private boolean exile$fittedPulse(@Coerce Object behaviour, Level level, @Coerce Object arm, Block block,
            BlockPos at, BlockState state, BlockEntity target, Operation<Boolean> fire,
            @Share("exile$ray") LocalRef<List<Vec3>> ray, @Local(argsOnly = true) long cost) {
        if (!FrameOptics.protects(target))
            return fire.call(behaviour, level, arm, block, at, state, target);
        return arm == this && level instanceof ServerLevel server && arm instanceof BlockEntity emitter
                && state.getBlock() == block && DirectBeams.reflected(server, emitter, at, state, target, ray.get(), cost);
    }
}

package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile_core.compat.CreateBreaks;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.kinetics.RotationPropagator;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Create's machine breaks (#1274). {@code propagateNewSource} pops the current block with
 * {@code level.destroyBlock(pos, true)} at three places (Create 6.0.10): over-speed or flicker, opposing directions, and
 * two speeds meeting in one network. Every pop is recorded in {@link CreateBreaks} for Field Repair. Overclock: the
 * method's first two {@code Math.abs(float)} calls are the over-speed test ({@code |speed| > maxRotationSpeed} both
 * ways between the block and a neighbour); where either of the two is overclocked, or guarded by Percussive
 * Maintenance's Fixed It (#1280), they read 0, so that pair never pops for speed ({@link CreateBreaks#speedExempt}).
 * Flicker and conflicts still pop it. Applied only with Create loaded ({@code CompatMixinPlugin}).
 */
@Mixin(value = RotationPropagator.class, remap = false)
abstract class RotationPropagatorMixin {
    @WrapOperation(method = "propagateNewSource", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;destroyBlock(Lnet/minecraft/core/BlockPos;Z)Z"))
    private static boolean exile$recordPop(Level level, BlockPos pos, boolean drop, Operation<Boolean> original) {
        BlockState state = level.getBlockState(pos);
        boolean popped = original.call(level, pos, drop);
        if (popped) CreateBreaks.popped(level, pos, state);
        return popped;
    }

    @WrapOperation(method = "propagateNewSource", at = {
            @At(value = "INVOKE", target = "Ljava/lang/Math;abs(F)F", ordinal = 0),
            @At(value = "INVOKE", target = "Ljava/lang/Math;abs(F)F", ordinal = 1)})
    private static float exile$overclock(float speed, Operation<Float> original,
                                         @Local(ordinal = 0) KineticBlockEntity current, @Local(ordinal = 1) KineticBlockEntity neighbour) {
        Level level = current.getLevel();
        if (CreateBreaks.speedExempt(level, current.getBlockPos()) || CreateBreaks.speedExempt(level, neighbour.getBlockPos())) return 0;
        return original.call(speed);
    }
}

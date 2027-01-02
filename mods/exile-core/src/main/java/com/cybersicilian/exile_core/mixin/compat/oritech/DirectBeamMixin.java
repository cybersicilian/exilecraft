package com.cybersicilian.exile_core.mixin.compat.oritech;

import com.cybersicilian.exile_core.compat.laser.DirectBeams;
import com.cybersicilian.exile_core.compat.belt.BeltDriveHolder;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalIntRef;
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

/**
 * Oritech 1.2.14 chooses the target and pays only on a successful block action.
 * Scope the corrected wire price to that call. Native hits, cutting and hunting
 * keep the arm's normal accounting. The fork owns its own beam path.
 */
@Pseudo
@Mixin(targets = "rearth.oritech.block.entity.interaction.LaserArmBlockEntity", remap = false)
abstract class DirectBeamMixin implements DirectBeams.Emitter {
    @Shadow public Vec3 laserHead;
    @Shadow @Final private int range;
    @Shadow public abstract boolean canPassThrough(BlockState state, BlockPos at);
    @Shadow public abstract int energyRequiredToFire();
    @Shadow public abstract BlockPos getCurrentTarget();

    @Override public Vec3 exile$beamOrigin() { return laserHead; }
    @Override public int exile$beamRange() { return range; }

    /** Ordinary belts pass the ray to cargo. Only a fitted pulley is a terminal.
     * A wire-only pulley still refuses payment through the normal sink. */
    @ModifyReturnValue(method = "canPassThrough", at = @At("RETURN"), require = 1)
    private boolean exile$pulleyStopsRay(boolean pass, BlockState state, BlockPos pos) {
        if (!pass || !DirectBeams.powered(state) || !((Object) this instanceof BlockEntity arm)
                || !(arm.getLevel() instanceof ServerLevel level) || !level.hasChunkAt(pos)) return pass;
        var target = level.getBlockEntity(pos);
        return !(target instanceof BeltDriveHolder belt && belt.exile$pulley() != null
                && DirectBeams.intercepts(state.getBlock(), target));
    }

    @WrapOperation(method = "fireAtBlocks", require = 1, allow = 1, at = @At(value = "INVOKE", target =
            "Lrearth/oritech/block/behavior/LaserArmBlockBehavior;fireAtBlock(Lnet/minecraft/world/level/Level;" +
            "Lrearth/oritech/block/entity/interaction/LaserArmBlockEntity;Lnet/minecraft/world/level/block/Block;" +
            "Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;" +
            "Lnet/minecraft/world/level/block/entity/BlockEntity;)Z"))
    private boolean exile$directPulse(@Coerce Object behaviour, Level level, @Coerce Object arm, Block block,
            BlockPos at, BlockState state, BlockEntity target, Operation<Boolean> fire,
            @Share("exile$wireCost") LocalIntRef cost) {
        if (arm == this && level instanceof ServerLevel server && arm instanceof BlockEntity emitter
                && state.getBlock() == block) {
            int price = DirectBeams.deliver(server, emitter, at, state, target);
            if (price > 0) {
                cost.set(price);
                return true;
            }
        }
        if (DirectBeams.intercepts(block, target)) return false;
        return fire.call(behaviour, level, arm, block, at, state, target);
    }

    @ModifyExpressionValue(method = "fireAtBlocks", require = 1, allow = 1, at = @At(value = "INVOKE", target =
            "Lrearth/oritech/block/entity/interaction/LaserArmBlockEntity;energyRequiredToFire()I"))
    private int exile$wireCost(int stock, @Share("exile$wireCost") LocalIntRef cost) {
        return cost.get() == 0 ? stock : cost.get();
    }
}

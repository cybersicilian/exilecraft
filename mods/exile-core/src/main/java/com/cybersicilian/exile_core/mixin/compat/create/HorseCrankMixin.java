package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile_core.compat.DraftCircle;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.kinetics.base.GeneratingKineticBlockEntity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Create Horse Power 1.1.0 selects the worker, path and RPM. Only a completed step drives the shaft. */
@Mixin(targets = "net.steampn.createhorsepower.blocks.horse_crank.HorseCrankTileEntity", remap = false)
abstract class HorseCrankMixin {
    @Unique private final DraftCircle exile$circle = new DraftCircle();
    @Unique private boolean exile$stepped;

    // After Create ticks, before the mod scans its floor. Do not force a neighbouring chunk to load.
    @Inject(method = "tick", at = @At(value = "INVOKE", target =
            "Lnet/steampn/createhorsepower/blocks/horse_crank/HorseCrankTileEntity;getValidSurroundingPathBlocks()[Lnet/minecraft/world/level/block/Block;"),
            cancellable = true, require = 1)
    private void exile$begin(CallbackInfo ci) {
        exile$stepped = false;
        var crank = (GeneratingKineticBlockEntity) (Object) this;
        var at = crank.getBlockPos();
        if (!crank.getLevel().hasChunksAt(at.offset(-4, -1, -4), at.offset(4, 3, 4))) {
            exile$stopIdle(crank);
            ci.cancel();
        }
    }

    @Inject(method = "moveWorkerTo", at = @At("HEAD"), cancellable = true, require = 1)
    private void exile$rest(Mob mob, CallbackInfo ci) {
        var crank = (GeneratingKineticBlockEntity) (Object) this;
        if (!DraftCircle.ready(mob, crank.getBlockPos())) ci.cancel();
    }

    @WrapOperation(method = "moveWorkerTo", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Mob;teleportTo(DDD)V"), require = 1)
    private void exile$step(Mob mob, double x, double y, double z, Operation<Void> move) {
        var crank = (GeneratingKineticBlockEntity) (Object) this;
        if (!exile$circle.clear(mob, crank.getBlockPos(), x, y, z)) return;
        double oldX = mob.getX(), oldZ = mob.getZ();
        move.call(mob, x, y, z);
        exile$stepped = mob.getX() != oldX || mob.getZ() != oldZ;
    }

    @Inject(method = "getGeneratedSpeed", at = @At("HEAD"), cancellable = true, require = 1)
    private void exile$power(CallbackInfoReturnable<Float> cir) {
        var crank = (GeneratingKineticBlockEntity) (Object) this;
        var level = crank.getLevel();
        if (level != null && level.isClientSide) {
            cir.setReturnValue(crank.hasSource() ? 0f : crank.getTheoreticalSpeed());
        } else if (!exile$stepped) cir.setReturnValue(0f);
    }

    // Invalid floors can return before updateAnimation, including on a freshly loaded crank.
    @Inject(method = "tick", at = @At("RETURN"), require = 1)
    private void exile$settle(CallbackInfo ci) {
        var crank = (GeneratingKineticBlockEntity) (Object) this;
        if (!exile$stepped && crank.getLevel() != null && !crank.getLevel().isClientSide) exile$stopIdle(crank);
    }

    @Unique
    private static void exile$stopIdle(GeneratingKineticBlockEntity crank) {
        if (!crank.hasSource() && crank.getTheoreticalSpeed() != 0) crank.updateGeneratedRotation();
    }
}

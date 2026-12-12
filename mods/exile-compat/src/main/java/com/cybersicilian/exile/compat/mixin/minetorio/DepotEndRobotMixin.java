package com.cybersicilian.exile.compat.mixin.minetorio;

import com.cybersicilian.exile.compat.minetorio.DepotEnds;
import com.projectreddog.minetorio.storage.ChestBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A logistic robot re-resolves its source and destination each trip with its private {@code chest(BlockPos)}, which
 * knows only MineTorio's chests. Where no chest stands, a Create depot or weighted ejector answers as its
 * {@link com.cybersicilian.exile.compat.minetorio.DepotEnd} (#2369, #3399): the robot picks up from it and unloads onto it.
 */
@Pseudo
@Mixin(targets = "com.projectreddog.minetorio.logistics.LogisticRobotEntity", remap = false)
public abstract class DepotEndRobotMixin {
    @Inject(method = "chest", remap = false, cancellable = true, at = @At("RETURN"))
    private void exile_compat$depotEnd(BlockPos pos, CallbackInfoReturnable<ChestBlockEntity> cir) {
        if (cir.getReturnValue() != null) return;
        if (((Entity) (Object) this).level() instanceof ServerLevel level) {
            ChestBlockEntity end = DepotEnds.at(level, pos);
            if (end != null) cir.setReturnValue(end);
        }
    }
}

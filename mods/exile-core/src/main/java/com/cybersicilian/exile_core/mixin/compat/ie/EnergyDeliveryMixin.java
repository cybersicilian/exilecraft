package com.cybersicilian.exile_core.mixin.compat.ie;

import blusunrize.immersiveengineering.api.wires.localhandlers.EnergyTransferHandler;
import com.cybersicilian.exile_core.progress.WorkEvidence;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Measure the endpoints of a delivered path, including runs split over several relays. */
@Mixin(value = EnergyTransferHandler.class, remap = false)
abstract class EnergyDeliveryMixin {
    @Unique private Level exile$level;
    @Unique private long exile$lastCredit = -40;

    @Inject(method = "update", at = @At("HEAD"))
    private void exile$begin(Level level, CallbackInfo ci) {
        exile$level = level;
    }

    @WrapOperation(method = "transferPower", at = @At(value = "INVOKE", target =
            "Lblusunrize/immersiveengineering/api/wires/localhandlers/EnergyTransferHandler$EnergyConnector;insertEnergy(I)V"))
    private void exile$deliver(EnergyTransferHandler.EnergyConnector sink, int amount, Operation<Void> insert,
                               @Local EnergyTransferHandler.Path path) {
        insert.call(sink, amount);
        if (amount <= 0 || exile$level == null || !WorkEvidence.sample(exile$level.getGameTime(), exile$lastCredit)) return;
        var from = path.start.position();
        var to = path.end.position();
        if (from.distSqr(to) >= 64) {
            exile$lastCredit = exile$level.getGameTime();
            WorkEvidence.span(exile$level, from, to);
        }
    }
}

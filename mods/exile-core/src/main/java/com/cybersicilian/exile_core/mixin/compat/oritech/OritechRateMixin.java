package com.cybersicilian.exile_core.mixin.compat.oritech;

import com.cybersicilian.exile.rules.factory.MachineBoost;
import com.cybersicilian.exile_core.multiblock.service.ServiceLink;
import com.cybersicilian.exile_core.boost.MachineBoosts;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Drive shards and echo cores in Oritech's machines (#1116), through Oritech's own rate code: its speed multiplier is
 * the recipe time (smaller is faster) and its per-tick draw is {@code energyPerTick * efficiency / speed}. So the
 * speed multiplier is divided by the boost's speed, and efficiency multiplied by power over speed, which leaves the
 * per-tick draw at {@link MachineBoost#power()} times Oritech's. A generator gets the same: it burns faster and gives
 * more, its fuel lasting less per joule. Covers every machine built on {@code UpgradableMachineBlockEntity}, after its
 * own addons. Only vanilla types are named (Exile Core has no compile dependency on Oritech); applied with Oritech.
 */
@Pseudo
@Mixin(targets = "rearth.oritech.block.base.entity.UpgradableMachineBlockEntity", remap = false)
abstract class OritechRateMixin {
    @Inject(method = "getSpeedMultiplier()F", at = @At("RETURN"), cancellable = true, require = 0)
    private void exile$boostSpeed(CallbackInfoReturnable<Float> cir) {
        var u = com.cybersicilian.exile_core.multiblock.upgrade.MachineUpgrades.stats((BlockEntity) (Object) this);
        var service = ServiceLink.external((BlockEntity) (Object) this);
        if (u.count() > 0 || service.count() > 0)
            cir.setReturnValue((float) (cir.getReturnValueF() * u.workTime() * service.workTime()));
    }

    @Inject(method = "getEfficiencyMultiplier()F", at = @At("RETURN"), cancellable = true, require = 0)
    private void exile$boostPower(CallbackInfoReturnable<Float> cir) {
        var u = com.cybersicilian.exile_core.multiblock.upgrade.MachineUpgrades.stats((BlockEntity) (Object) this);
        var service = ServiceLink.external((BlockEntity) (Object) this);
        if (u.count() > 0 || service.count() > 0)
            cir.setReturnValue((float) (cir.getReturnValueF() * u.fuel() * service.fuel()));
    }
}

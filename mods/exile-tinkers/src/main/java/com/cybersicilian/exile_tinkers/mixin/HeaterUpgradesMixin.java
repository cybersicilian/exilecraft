package com.cybersicilian.exile_tinkers.mixin;

import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeStats;
import com.cybersicilian.exile_tinkers.upgrade.SmelteryUpgrades;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import slimeknights.mantle.block.entity.MantleBlockEntity;
import slimeknights.tconstruct.smeltery.block.entity.module.MeltingModule;

/**
 * A Tinkers melting slot heats faster under its heater's speed upgrades (#2408): the heat added per tick
 * ({@code heatItem}'s second argument) is divided by the work-time multiplier ({@link SmelteryUpgrades}).
 */
@Mixin(value = MeltingModule.class, remap = false)
abstract class HeaterUpgradesMixin {
    @Shadow(remap = false)
    @Final
    private MantleBlockEntity parent;

    @ModifyVariable(method = "heatItem", at = @At("HEAD"), argsOnly = true, ordinal = 1, remap = false, require = 0)
    private int exile_tinkers$faster(int amount) {
        UpgradeStats s = SmelteryUpgrades.of(parent);
        if (s.count() == 0 || amount <= 0) return amount;
        return Math.max(1, (int) Math.round(amount / s.workTime()));
    }
}

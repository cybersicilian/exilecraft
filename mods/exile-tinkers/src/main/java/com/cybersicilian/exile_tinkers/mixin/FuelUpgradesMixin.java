package com.cybersicilian.exile_tinkers.mixin;

import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeStats;
import com.cybersicilian.exile_tinkers.upgrade.SmelteryUpgrades;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import slimeknights.mantle.block.entity.MantleBlockEntity;
import slimeknights.tconstruct.smeltery.block.entity.module.FuelModule;

/**
 * A Tinkers heater burns less fuel under efficiency upgrades (#2408): what {@code decreaseFuel} takes is multiplied by
 * the fuel multiplier ({@link SmelteryUpgrades}), the fraction carried to the next call so small burns still add up.
 */
@Mixin(value = FuelModule.class, remap = false)
abstract class FuelUpgradesMixin {
    @Shadow(remap = false)
    @Final
    protected MantleBlockEntity parent;

    @Unique
    private double exile_tinkers$carry;

    @ModifyVariable(method = "decreaseFuel", at = @At("HEAD"), argsOnly = true, remap = false, require = 0)
    private int exile_tinkers$thrifty(int amount) {
        UpgradeStats s = SmelteryUpgrades.of(parent);
        if (s.count() == 0 || amount <= 0) return amount;
        exile_tinkers$carry += amount * s.fuel();
        int take = (int) exile_tinkers$carry;
        exile_tinkers$carry -= take;
        return take;
    }
}

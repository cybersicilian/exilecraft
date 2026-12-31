package com.cybersicilian.exile_core.mixin.compat.draconicevolution.client;

import com.cybersicilian.exile.rules.units.EnergyUnits;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Pseudo
@Mixin(targets = "com.brandon3055.draconicevolution.client.render.hud.ShieldHudElement", remap = false)
abstract class ShieldPowerMixin {
    @WrapOperation(method = "tick", at = @At(value = "INVOKE",
            target = "Lcom/brandon3055/brandonscore/utils/Utils;formatNumber(J)Ljava/lang/String;"))
    private String exile$charge(long n, Operation<String> original) {
        return EnergyUnits.joules(n);
    }

    @ModifyConstant(method = {"tick", "setupExample"}, constant = @Constant(stringValue = "op.brandonscore.op"))
    private String exile$title(String key) {
        return "op.brandonscore.charge";
    }

    @ModifyConstant(method = "setupExample", constant = @Constant(stringValue = ": 42M"))
    private String exile$example(String text) {
        return ": " + EnergyUnits.joules(42_000_000);
    }
}

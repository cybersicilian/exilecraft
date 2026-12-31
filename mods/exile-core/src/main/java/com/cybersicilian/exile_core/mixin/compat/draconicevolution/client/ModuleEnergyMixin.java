package com.cybersicilian.exile_core.mixin.compat.draconicevolution.client;

import com.cybersicilian.exile.rules.units.EnergyUnits;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

@Pseudo
@Mixin(targets = "com.brandon3055.draconicevolution.api.modules.items.EnergyModuleItem", remap = false)
abstract class ModuleEnergyMixin {
    @WrapOperation(method = "appendHoverText", at = @At(value = "INVOKE",
            target = "Lcom/brandon3055/brandonscore/utils/Utils;formatNumber(J)Ljava/lang/String;"))
    private String exile$charge(long n, Operation<String> original) {
        return EnergyUnits.joules(n);
    }

    @ModifyExpressionValue(method = "appendHoverText", at = @At(value = "INVOKE", ordinal = 1,
            target = "Lnet/minecraft/network/chat/Component;translatable(Ljava/lang/String;)Lnet/minecraft/network/chat/MutableComponent;"))
    private MutableComponent exile$unit(MutableComponent unit) {
        return Component.empty();
    }
}

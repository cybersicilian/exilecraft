package com.cybersicilian.exile_core.mixin.compat.draconicevolution.client;

import com.cybersicilian.exile.rules.units.EnergyUnits;
import com.cybersicilian.exile.rules.units.PhysicalUnits;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Pseudo
@Mixin(targets = "com.brandon3055.draconicevolution.client.gui.EnergyCoreGui", remap = false)
abstract class CoreDisplayMixin {
    @WrapOperation(method = "lambda$buildGui$35", at = @At(value = "INVOKE",
            target = "Lcom/brandon3055/draconicevolution/lib/OPStorageOP;getReadableCapacity()Lnet/minecraft/network/chat/Component;"))
    private static Component exile$capacity(@Coerce Object storage, Operation<Component> original) {
        long capacity = ((CoreStorageView) storage).exile$limit();
        return Component.literal(capacity == Long.MAX_VALUE ? "∞ J" : EnergyUnits.joules(capacity));
    }

    @WrapOperation(method = "lambda$buildGui$33", at = @At(value = "INVOKE",
            target = "Lcom/brandon3055/draconicevolution/lib/OPStorageOP;getReadable()Lnet/minecraft/network/chat/Component;"))
    private static Component exile$charge(@Coerce Object storage, Operation<Component> original) {
        return Component.literal(PhysicalUnits.largeStore(((CoreStorageView) storage).exile$charge()));
    }

    @WrapOperation(method = "lambda$buildGui$32", at = @At(value = "INVOKE",
            target = "Lcom/brandon3055/draconicevolution/lib/OPStorageOP;getScientific()Ljava/lang/String;"))
    private String exile$detail(@Coerce Object storage, Operation<String> original) {
        return PhysicalUnits.largeStore(((CoreStorageView) storage).exile$charge());
    }

    @ModifyExpressionValue(method = {"lambda$buildGui$33", "lambda$buildGui$35"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/network/chat/Component;translatable(Ljava/lang/String;)Lnet/minecraft/network/chat/MutableComponent;"))
    private static MutableComponent exile$storedUnit(MutableComponent unit) {
        return Component.empty();
    }

    @WrapOperation(method = "genIOText", at = @At(value = "INVOKE",
            target = "Lcom/brandon3055/brandonscore/utils/Utils;formatNumber(J)Ljava/lang/String;"))
    private String exile$power(long n, Operation<String> original) {
        return EnergyUnits.watts(n);
    }

    @ModifyExpressionValue(method = "genIOText", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/network/chat/Component;translatable(Ljava/lang/String;)Lnet/minecraft/network/chat/MutableComponent;"))
    private MutableComponent exile$rateUnit(MutableComponent unit) {
        return Component.empty();
    }

    @ModifyConstant(method = "genIOText", constant = {@Constant(stringValue = "/t, "), @Constant(stringValue = "/t")})
    private String exile$separator(String text) {
        return text.substring(2);
    }
}

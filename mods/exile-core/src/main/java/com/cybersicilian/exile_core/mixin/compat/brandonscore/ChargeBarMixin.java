package com.cybersicilian.exile_core.mixin.compat.brandonscore;

import com.cybersicilian.exile.rules.units.EnergyUnits;
import com.cybersicilian.exile.rules.units.PhysicalUnits;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Capacity and stored energy use joules. IOTracker supplies per-tick flow even on the net line. */
@Pseudo
@Mixin(targets = "com.brandon3055.brandonscore.client.gui.modulargui.ShaderEnergyBar", remap = false)
abstract class ChargeBarMixin {
    @WrapOperation(method = "lambda$opEnergyFormatter$3", at = @At(value = "INVOKE",
            target = "Lcodechicken/lib/util/FormatUtil;addCommas(J)Ljava/lang/String;"))
    private static String exile$exact(long n, Operation<String> original) {
        return PhysicalUnits.stored(n);
    }

    @WrapOperation(method = "lambda$opEnergyFormatter$3", at = @At(value = "INVOKE",
            target = "Lcodechicken/lib/util/FormatUtil;formatNumber(J)Ljava/lang/String;"))
    private static String exile$compact(long n, Operation<String> original) {
        return EnergyUnits.joules(n);
    }

    @WrapOperation(method = "lambda$opEnergyFormatter$3", at = @At(value = "INVOKE",
            target = "Lcom/brandon3055/brandonscore/utils/Utils;formatNumber(J)Ljava/lang/String;"))
    private static String exile$flow(long n, Operation<String> original) {
        return PhysicalUnits.output(n);
    }

    @ModifyArg(method = "lambda$opEnergyFormatter$3", at = @At(value = "INVOKE", ordinal = 5,
            target = "Lnet/minecraft/network/chat/Component;literal(Ljava/lang/String;)Lnet/minecraft/network/chat/MutableComponent;"))
    private static String exile$net(String text) {
        long n = Long.parseLong(text.strip());
        return (n > 0 ? " +" : " ") + EnergyUnits.watts(n);
    }

    @ModifyExpressionValue(method = "lambda$opEnergyFormatter$3", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/network/chat/Component;translatable(Ljava/lang/String;)Lnet/minecraft/network/chat/MutableComponent;"))
    private static MutableComponent exile$symbol(MutableComponent unit) {
        return unit.getContents() instanceof TranslatableContents key && key.getKey().equals("mod_gui.brandonscore.energy_bar.op")
                ? Component.empty() : unit;
    }
}

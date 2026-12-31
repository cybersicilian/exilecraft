package com.cybersicilian.exile_core.mixin.compat.brandonscore;

import com.cybersicilian.exile.rules.units.PhysicalUnits;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalLongRef;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** One OP crosses the IOPStorage energy bridge as one FE. Use the two raw longs
 * before the original client formatter rounds them and appends a single unit. */
@Pseudo
@Mixin(targets = "com.brandon3055.brandonscore.utils.EnergyUtils", remap = false)
abstract class ItemChargeMixin {
    @ModifyExpressionValue(method = "addEnergyInfo", at = @At(value = "INVOKE",
            target = "Lcom/brandon3055/brandonscore/api/power/IOPStorage;getOPStored()J"))
    private static long exile$charge(long n, @Share("charge") LocalLongRef charge) {
        charge.set(n);
        return n;
    }

    @ModifyExpressionValue(method = "addEnergyInfo", at = @At(value = "INVOKE",
            target = "Lcom/brandon3055/brandonscore/api/power/IOPStorage;getMaxOPStored()J"))
    private static long exile$capacity(long n, @Share("capacity") LocalLongRef capacity) {
        capacity.set(n);
        return n;
    }

    @ModifyExpressionValue(method = "addEnergyInfo", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/network/chat/Component;literal(Ljava/lang/String;)Lnet/minecraft/network/chat/MutableComponent;"))
    private static MutableComponent exile$amount(MutableComponent original,
            @Share("charge") LocalLongRef charge, @Share("capacity") LocalLongRef capacity) {
        return Component.translatable("op.brandonscore.charge").append(": " + PhysicalUnits.stored(charge.get(), capacity.get()));
    }
}

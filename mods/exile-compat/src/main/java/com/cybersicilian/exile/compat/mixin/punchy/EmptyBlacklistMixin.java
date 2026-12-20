package com.cybersicilian.exile.compat.mixin.punchy;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Punchy 3.2c has a null fast path. An empty blacklist cannot match even virtual or dual-hand item keys. */
@Pseudo
@Mixin(targets = "punchy.config.PunchyConfig", remap = false)
abstract class EmptyBlacklistMixin {
    @ModifyExpressionValue(method = "findBlacklistMatch(Lnet/minecraft/world/item/ItemStack;)Ljava/lang/String;",
            at = @At(value = "FIELD", target = "Lpunchy/config/PunchyConfig$Data;itemBlacklist:Ljava/util/List;",
                    ordinal = 0, remap = false), require = 0, remap = false)
    private static List<String> exile$skipEmptyKeys(List<String> value) {
        return value != null && value.isEmpty() ? null : value;
    }
}

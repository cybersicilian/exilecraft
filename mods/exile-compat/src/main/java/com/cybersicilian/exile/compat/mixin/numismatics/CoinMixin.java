package com.cybersicilian.exile.compat.mixin.numismatics;

import com.cybersicilian.exile.compat.numismatics.Denominations;
import com.cybersicilian.exile.compat.numismatics.NumismaticsBridge;
import dev.ithundxr.createnumismatics.content.backend.Coin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Numismatics' six denominations in the pack's copper ({@link Denominations}), named by our own keys so its price rows
 * and balances read copper, silver and gold, not spurs and cogs (#507).
 */
@Mixin(value = Coin.class, remap = false)
abstract class CoinMixin {
    @Inject(method = "<clinit>", at = @At("TAIL"))
    private static void exile_compat$copperDenominations(CallbackInfo ci) {
        for (Coin coin : Coin.values()) {
            ((CoinAccessor) (Object) coin).exile_compat$setValue(Denominations.copper(coin.ordinal()));
        }
    }

    @Inject(method = "getTranslationKey", at = @At("HEAD"), cancellable = true)
    private void exile_compat$copperName(CallbackInfoReturnable<String> cir) {
        cir.setReturnValue(NumismaticsBridge.translationKey((Coin) (Object) this));
    }
}

package com.cybersicilian.exile.compat.mixin.numismatics;

import com.cybersicilian.exile.compat.numismatics.NumismaticsBridge;
import dev.ithundxr.createnumismatics.content.backend.Coin;
import dev.ithundxr.createnumismatics.content.coins.CoinDisplaySlot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The coin icon beside a price row shows the pack coin it stands for (ten of them for the tens), #507. */
@Mixin(value = CoinDisplaySlot.class, remap = false)
abstract class CoinDisplaySlotMixin {
    @Shadow
    @Final
    private Coin coin;

    @Inject(method = "getItem", at = @At("HEAD"), cancellable = true)
    private void exile_compat$packCoin(CallbackInfoReturnable<ItemStack> cir) {
        cir.setReturnValue(NumismaticsBridge.display(coin));
    }
}

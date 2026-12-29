package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.skills.KeeperStock;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MerchantOffer.class)
abstract class KeeperStockMixin implements KeeperStock {
    @Unique private Merchant exile$merchant;
    @Unique private Mob exile$keeper;

    @Override public void exile$keepFor(Merchant merchant, Mob keeper) {
        exile$merchant = merchant;
        exile$keeper = keeper;
    }

    @Inject(method = "isOutOfStock", at = @At("HEAD"), cancellable = true)
    private void exile$holdLastSale(CallbackInfoReturnable<Boolean> result) {
        if (exile$merchant == null) return;
        var offer = (MerchantOffer) (Object) this;
        if (offer.getMaxUses() - offer.getUses() == 1 && KeeperStock.held(exile$merchant, exile$keeper))
            result.setReturnValue(true);
    }
}

package com.cybersicilian.exile.compat.mixin.numismatics;

import com.cybersicilian.exile.compat.numismatics.NumismaticsBridge;
import com.cybersicilian.exile.compat.numismatics.TownSalepoints;
import dev.ithundxr.createnumismatics.content.backend.Coin;
import dev.ithundxr.createnumismatics.content.coins.DiscreteCoinBag;
import dev.ithundxr.createnumismatics.content.salepoint.SalepointBlockEntity;
import java.util.UUID;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A Salepoint with no card banks its takings in its owner's Town Ledger account instead of a coin till (as
 * {@link VendorBlockEntityMixin} does for Vendors), fires {@code exile_commons:sell} on completed sales, and lets the
 * town buy stocked goods from a Salepoint standing on town ground once per in-game day (#3283).
 */
@Mixin(value = SalepointBlockEntity.class, remap = false)
abstract class SalepointBlockEntityMixin {
    @Shadow
    protected UUID owner;
    @Shadow
    @Final
    protected DiscreteCoinBag inventory;

    @Shadow
    public abstract UUID getDepositAccount();

    @Inject(method = "addCoin", at = @At("HEAD"), cancellable = true)
    private void exile_compat$bankTakings(Coin coin, int count, CallbackInfo ci) {
        SalepointBlockEntity self = (SalepointBlockEntity) (Object) this;
        if (count > 0) {
            TownSalepoints.onSale(self, owner);
            if (getDepositAccount() == null
                    && NumismaticsBridge.credit(self.getLevel(), owner, coin.toSpurs(count))) {
                ci.cancel();
            }
        }
    }

    @Inject(method = "lazyTick", at = @At("HEAD"))
    private void exile_compat$townBuysAndFlushTill(CallbackInfo ci) {
        SalepointBlockEntity self = (SalepointBlockEntity) (Object) this;
        if (getDepositAccount() == null && NumismaticsBridge.flushTill(self.getLevel(), owner, inventory)) {
            ((BlockEntity) self).setChanged();
        }
        TownSalepoints.tick(self, owner);
    }
}

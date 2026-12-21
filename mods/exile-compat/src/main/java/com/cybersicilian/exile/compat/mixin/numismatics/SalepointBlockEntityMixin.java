package com.cybersicilian.exile.compat.mixin.numismatics;

import com.cybersicilian.exile.compat.numismatics.NumismaticsBridge;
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
 * {@link VendorBlockEntityMixin} does for Vendors), keeps its takings in the owner's Town Ledger account. Town purchases are disabled pending #3283.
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
        // The Salepoint buffer contains customer offers, not the owner's stock.
        // Do not let the town consume it until #3283 has a correct sale path.
    }
}

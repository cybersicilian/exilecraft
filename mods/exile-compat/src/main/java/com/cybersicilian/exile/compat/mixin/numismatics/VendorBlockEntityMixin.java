package com.cybersicilian.exile.compat.mixin.numismatics;

import com.cybersicilian.exile.compat.numismatics.NumismaticsBridge;
import dev.ithundxr.createnumismatics.content.backend.Coin;
import dev.ithundxr.createnumismatics.content.backend.IDeductable;
import dev.ithundxr.createnumismatics.content.coins.DiscreteCoinBag;
import dev.ithundxr.createnumismatics.content.vendor.VendorBlockEntity;
import java.util.UUID;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A Vendor with no card banks its takings in its owner's account (the Town Ledger) instead of a till of Numismatics
 * coins, and buys from players out of that account (#507). A card in the Vendor still names the account, as before.
 */
@Mixin(value = VendorBlockEntity.class, remap = false)
abstract class VendorBlockEntityMixin {
    @Shadow
    protected UUID owner;
    @Shadow
    @Final
    protected DiscreteCoinBag inventory;

    @Shadow
    public abstract UUID getDepositAccount();

    @Inject(method = "addCoin", at = @At("HEAD"), cancellable = true)
    private void exile_compat$bankTakings(Coin coin, int count, CallbackInfo ci) {
        if (count > 0 && getDepositAccount() == null
                && NumismaticsBridge.credit(((BlockEntity) (Object) this).getLevel(), owner, coin.toSpurs(count))) {
            ci.cancel();
        }
    }

    @Inject(method = "getDeductable", at = @At("RETURN"), cancellable = true)
    private void exile_compat$ownerFunds(CallbackInfoReturnable<IDeductable> cir) {
        if (cir.getReturnValue() != null) return;
        IDeductable funds = NumismaticsBridge.ownerFunds(((BlockEntity) (Object) this).getLevel(), owner);
        if (funds != null) cir.setReturnValue(funds);
    }

    @Inject(method = "lazyTick", at = @At("HEAD"))
    private void exile_compat$emptyTill(CallbackInfo ci) {
        BlockEntity self = (BlockEntity) (Object) this;
        if (getDepositAccount() == null && NumismaticsBridge.flushTill(self.getLevel(), owner, inventory)) self.setChanged();
    }
}

package com.cybersicilian.exile.compat.mixin.numismatics;

import com.cybersicilian.exile.compat.numismatics.NumismaticsBridge;
import dev.ithundxr.createnumismatics.content.backend.Coin;
import dev.ithundxr.createnumismatics.content.coins.DiscreteCoinBag;
import dev.ithundxr.createnumismatics.content.depositor.AbstractDepositorBlockEntity;
import java.util.UUID;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Andesite and Brass Depositors (train tolls, paid doors) with no card bank the toll in their owner's account (the
 * Town Ledger) instead of a till of Numismatics coins (#507).
 */
@Mixin(value = AbstractDepositorBlockEntity.class, remap = false)
abstract class AbstractDepositorBlockEntityMixin {
    @Shadow
    protected UUID owner;
    @Shadow
    @Final
    protected DiscreteCoinBag inventory;

    @Shadow
    public abstract UUID getDepositAccount();

    @Inject(method = "addCoin", at = @At("HEAD"), cancellable = true)
    private void exile_compat$bankToll(Coin coin, int count, CallbackInfo ci) {
        if (count > 0 && getDepositAccount() == null
                && NumismaticsBridge.credit(((BlockEntity) (Object) this).getLevel(), owner, coin.toSpurs(count))) {
            ci.cancel();
        }
    }

    @Inject(method = "lazyTick", at = @At("HEAD"))
    private void exile_compat$emptyTill(CallbackInfo ci) {
        BlockEntity self = (BlockEntity) (Object) this;
        if (getDepositAccount() == null && NumismaticsBridge.flushTill(self.getLevel(), owner, inventory)) self.setChanged();
    }
}

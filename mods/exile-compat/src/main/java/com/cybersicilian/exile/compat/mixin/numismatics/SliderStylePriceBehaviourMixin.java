package com.cybersicilian.exile.compat.mixin.numismatics;

import com.cybersicilian.exile.compat.numismatics.NumismaticsBridge;
import dev.ithundxr.createnumismatics.content.backend.Coin;
import dev.ithundxr.createnumismatics.content.backend.behaviours.SliderStylePriceBehaviour;
import dev.ithundxr.createnumismatics.content.backend.IDeductable;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The price on a Vendor and a Brass Depositor (#507): paid from the purse instead of Numismatics coins in the hand (a
 * card in the hand still pays from its account), a Vendor buying from a player pays into the purse, and the price shows
 * as Commons writes money. The owner's price stands as set: nothing indexes it to the server price level.
 *
 * <p>Also fixes how many times a Vendor can pay out: Numismatics weighs the account's balance (in spurs) against a
 * count of coins, so a Vendor whose account is short still "could pay", and outside a dev run then paid the seller
 * anyway, making money. Here the shortfall is counted in copper.
 */
@Mixin(value = SliderStylePriceBehaviour.class, remap = false)
abstract class SliderStylePriceBehaviourMixin {
    @Shadow
    @Final
    protected EnumMap<Coin, Integer> prices;
    @Shadow
    @Final
    protected Function<Coin, Integer> getCount;

    @Shadow
    public abstract int getTotalPrice();

    @Inject(method = "getMaxAvailablePayOut", at = @At("HEAD"), cancellable = true)
    private void exile_compat(int maxRepetitions, IDeductable deductable, CallbackInfoReturnable<Integer> cir) {
        long account = deductable == null ? 0 : deductable.getMaxWithdrawal();
        Map<Coin, Integer> taken = new EnumMap<>(Coin.class);
        for (int done = 0; done < maxRepetitions; done++) {
            for (Map.Entry<Coin, Integer> e : prices.entrySet()) {
                Coin coin = e.getKey();
                int price = e.getValue();
                int inTill = getCount.apply(coin) - taken.getOrDefault(coin, 0);
                if (inTill >= price) {
                    taken.merge(coin, price, Integer::sum);
                    continue;
                }
                long shortfall = (long) (price - inTill) * coin.value;
                if (account < shortfall) {
                    cir.setReturnValue(done);
                    return;
                }
                account -= shortfall;
                taken.merge(coin, inTill, Integer::sum);
            }
        }
        cir.setReturnValue(maxRepetitions);
    }

    @Redirect(method = "deduct(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;ZLdev/ithundxr/createnumismatics/content/backend/ReasonHolder;)Z",
            at = @At(value = "INVOKE", target = "Ldev/ithundxr/createnumismatics/content/coins/CoinItem;extract(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;Ljava/util/Map;Z)Z"))
    private boolean exile_compat$payFromPurse(Player player, InteractionHand hand, Map<Coin, Integer> coins, boolean onlyHand) {
        return NumismaticsBridge.pay(player, getTotalPrice());
    }

    @Inject(method = "pay", at = @At("HEAD"), cancellable = true)
    private void exile_compat$payIntoPurse(Player player, CallbackInfo ci) {
        NumismaticsBridge.payOut(player, getTotalPrice());
        ci.cancel();
    }

    @Inject(method = {"getCondensedPriceBreakdown", "getExtendedPriceBreakdown"}, at = @At("HEAD"), cancellable = true)
    private void exile_compat$priceInCoins(CallbackInfoReturnable<List<MutableComponent>> cir) {
        cir.setReturnValue(NumismaticsBridge.priceLines(getTotalPrice()));
    }
}

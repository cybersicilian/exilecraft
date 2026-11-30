package com.cybersicilian.exile.compat.mixin.numismatics;

import com.cybersicilian.exile.compat.numismatics.NumismaticsBridge;
import dev.ithundxr.createnumismatics.content.backend.Coin;
import dev.ithundxr.createnumismatics.content.depositor.AndesiteDepositorBlock;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** An Andesite Depositor takes its one coin's worth from the purse, not a Numismatics coin from the hand (#507). */
@Mixin(value = AndesiteDepositorBlock.class, remap = false)
abstract class AndesiteDepositorBlockMixin {
    @Redirect(method = "useItemOn",
            at = @At(value = "INVOKE", target = "Ldev/ithundxr/createnumismatics/content/coins/CoinItem;extract(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;Ldev/ithundxr/createnumismatics/content/backend/Coin;Z)Z"))
    private boolean exile_compat$payFromPurse(Player player, InteractionHand hand, Coin coin, boolean onlyHand) {
        return NumismaticsBridge.pay(player, coin.value);
    }
}

package com.cybersicilian.exile_frontier.mixin;

import com.cybersicilian.exile_frontier.boss.layer.LayerFights;
import com.cybersicilian.exile_frontier.boss.wither.WitherTithe;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Vanilla's Wither turns arrows aside under half health. The court's Wither does not (docs/bosses/10-wither.md §
 * Phase two: the cracked cage is a weak point for range all phase), so on the server its armour is off while the
 * tithe's fight is laid over it. The shimmer a client draws is its own reading of the health and is left alone.
 */
@Mixin(WitherBoss.class)
public abstract class WitherBossMixin {
    @Inject(method = "isPowered", at = @At("HEAD"), cancellable = true, require = 0)
    private void exileFrontier$noArmourInTheCourt(CallbackInfoReturnable<Boolean> cir) {
        WitherBoss self = (WitherBoss) (Object) this;
        if (!self.level().isClientSide && LayerFights.of(self, WitherTithe.class) != null) cir.setReturnValue(false);
    }
}

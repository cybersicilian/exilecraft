package com.cybersicilian.exile_core.mixin.compat.firstaid;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalIntRef;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** First Aid can finish ServerPlayer.die inside actuallyHurt. The outer hit must not spend a
 * totem or issue a second death. A cancelled death never advances the vanilla statistic. */
@Mixin(LivingEntity.class)
abstract class FatalHitMixin {
    @Inject(method = "hurt", at = @At("HEAD"))
    private void exile$beforeDamage(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir,
                                    @Share("deaths") LocalIntRef before) {
        if ((Object) this instanceof ServerPlayer player) {
            before.set(player.getStats().getValue(Stats.CUSTOM.get(Stats.DEATHS)));
        }
    }

    // Shared locals belong to one invocation, even for nested hits or another strike in the same tick.
    @WrapOperation(method = "hurt", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;checkTotemDeathProtection(Lnet/minecraft/world/damagesource/DamageSource;)Z"))
    private boolean exile$alreadyDied(LivingEntity entity, DamageSource source, Operation<Boolean> original,
                                      @Share("deaths") LocalIntRef before) {
        if (entity instanceof ServerPlayer player
                && player.getStats().getValue(Stats.CUSTOM.get(Stats.DEATHS)) > before.get()) return true;
        return original.call(entity, source);
    }
}

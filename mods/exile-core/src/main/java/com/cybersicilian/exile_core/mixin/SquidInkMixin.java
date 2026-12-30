package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.skills.FeatKit;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Squid;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
abstract class SquidInkMixin {
    @Inject(method = "addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z",
            at = @At("HEAD"), cancellable = true)
    private void exile$seeThroughInk(MobEffectInstance effect, Entity source, CallbackInfoReturnable<Boolean> result) {
        if (!((Object) this instanceof ServerPlayer p)) return;
        if (source instanceof Squid
                && (effect.getEffect() == MobEffects.BLINDNESS || effect.getEffect() == MobEffects.DARKNESS)
                && FeatKit.feat(p, "squid_ink")) result.setReturnValue(false);
        else if (com.cybersicilian.exile_core.skills.TrackPerks.clearSight(p,source,effect)) result.setReturnValue(false);
        else if (com.cybersicilian.exile_core.skills.QuirkPerks.mirror(p,effect,source)) result.setReturnValue(false);
    }
}

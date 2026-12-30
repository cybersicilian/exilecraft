package com.cybersicilian.exile_core.mixin.compat.firstaid;

import com.cybersicilian.exile_core.body.AcuteInjury;
import com.cybersicilian.exile_core.skills.ResiliencePerks;
import ichttt.mods.firstaid.api.damagesystem.AbstractPlayerDamageModel;
import ichttt.mods.firstaid.common.damagesystem.PlayerDamageModel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = PlayerDamageModel.class, remap = false)
abstract class AcuteInjuryMixin implements AcuteInjury {
    @Shadow private float acutePainIntensity;
    @Shadow public abstract void refreshPainState(Player player);
    @Invoker("calculateNewCurrentHealth") public abstract float exile$visibleHealth(Player player);

    @Override public boolean exile$cool(Player player) {
        if (acutePainIntensity <= 0) return false;
        acutePainIntensity = 0;
        refreshPainState(player);
        return true;
    }

    /** DamageDistribution calls this after cancellation and rollback, before vanilla health is synchronized. */
    @Inject(method = "registerDamageFeedback", at = @At("HEAD"))
    private void exile$actualDamage(Player player, DamageSource source, AbstractPlayerDamageModel before, CallbackInfo ci) {
        if (!(player instanceof ServerPlayer p) || !(before instanceof AcuteInjury original)) return;
        float old = original.exile$visibleHealth(p);
        float current = exile$visibleHealth(p);
        if (current < old) ResiliencePerks.landed(p, source, old, current);
    }
}

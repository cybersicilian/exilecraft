package com.cybersicilian.exile_core.mixin.guns;

import com.cybersicilian.exile_core.event.CombatEvents;
import com.nukateam.ntgl.common.foundation.entity.ProjectileEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** NTGL 3.2 drops the round from its damage source. Keep the actual weapon and paid effects through damage and death. */
@Pseudo
@Mixin(targets = "com.nukateam.ntgl.common.foundation.entity.ProjectileEntity", remap = false)
abstract class NtglRoundMixin {
    @Inject(method = "setWeapon", at = @At("TAIL"), remap = false)
    private void exile$rememberGun(net.minecraft.world.item.ItemStack gun,
            org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        com.cybersicilian.exile_core.compat.guns.NtglPerks.remember((ProjectileEntity)(Object)this, gun);
    }

    @Inject(method = "getDamageSource", at = @At("RETURN"), cancellable = true, remap = false)
    private void exile$keepRound(CallbackInfoReturnable<DamageSource> result) {
        var source = result.getReturnValue();
        var round = (ProjectileEntity)(Object)this;
        if (source.getEntity() instanceof ServerPlayer shooter && source.getDirectEntity() == shooter
                && CombatEvents.isGun(round.getWeapon())) {
            result.setReturnValue(new DamageSource(source.typeHolder(), round, shooter));
        }
    }
}

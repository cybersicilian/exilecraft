package com.cybersicilian.exile_core.mixin.compat.ars;

import com.cybersicilian.exile_core.compat.ars.ArsSpellcraft;
import com.hollingsworth.arsnouveau.api.spell.wrapped_caster.LivingCaster;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Mixed casts can share a tick. Settle the player's bar before Ars checks a price and as soon as it spends. */
@Mixin(value = LivingCaster.class, remap = false)
abstract class LivingManaMixin {
    @Shadow public LivingEntity livingEntity;

    @Inject(method = "enoughMana(I)Z", at = @At("HEAD"))
    private void exile$balance(int cost, CallbackInfoReturnable<Boolean> result) {
        if (livingEntity instanceof ServerPlayer player) ArsSpellcraft.mirror(player);
    }

    // A direct debit can skip enoughMana. Establish the balance before it, too.
    @Inject(method = "expendMana(I)V", at = {@At("HEAD"), @At("RETURN")})
    private void exile$settle(int cost, CallbackInfo ci) {
        if (livingEntity instanceof ServerPlayer player) ArsSpellcraft.mirror(player);
    }
}

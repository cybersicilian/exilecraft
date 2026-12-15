package com.cybersicilian.exile_frontier.mixin;

import com.cybersicilian.exile_frontier.boss.dragon.DragonSeal;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.boss.EnderDragonPart;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Notes which part of the dragon a hit landed on, since no event carries it (docs/bosses/11-ender-dragon.md § Model:
 * the head takes half again, the tail less, the wings tear). {@link DragonSeal} reads it when the hit's damage
 * comes through, and undoes vanilla's quarter rule for body hits.
 */
@Mixin(EnderDragon.class)
public abstract class EnderDragonMixin {
    @Inject(method = "hurt(Lnet/minecraft/world/entity/boss/EnderDragonPart;Lnet/minecraft/world/damagesource/DamageSource;F)Z",
            at = @At("HEAD"), require = 0)
    private void exileFrontier$notePart(EnderDragonPart part, DamageSource source, float damage, CallbackInfoReturnable<Boolean> cir) {
        DragonSeal.struck((EnderDragon) (Object) this, part);
    }
}

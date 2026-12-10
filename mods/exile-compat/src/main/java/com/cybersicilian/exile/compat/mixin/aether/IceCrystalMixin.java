package com.cybersicilian.exile.compat.mixin.aether;

import com.cybersicilian.exile.compat.aether.SunRally;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The Aether 1.5.10's ice crystal takes the Sun Spirit's rally rule ({@link SunRally}, #733) while it is in a rally: a
 * strike is a touch and an assisted pass (the jar's knocks it where the striker looks), a player reached who isn't
 * swinging takes a burst, and a block breaks it (the jar's bounces). Crystals outside a rally keep the jar's ways. Tied
 * to the Aether's {@code IceCrystal} by name; it extends {@link Projectile}, an ancestor.
 */
@Mixin(targets = "com.aetherteam.aether.entity.projectile.crystal.IceCrystal", remap = false)
abstract class IceCrystalMixin extends Projectile {
    protected IceCrystalMixin(EntityType<? extends Projectile> type, Level level) {
        super(type, level);
    }

    @Inject(method = "hurt", at = @At("HEAD"), cancellable = true)
    private void exile_compat$touch(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        Boolean handled = SunRally.struck(this, source);
        if (handled != null) cir.setReturnValue(handled);
    }

    @Inject(method = "onHitEntity", at = @At("HEAD"), cancellable = true)
    private void exile_compat$reach(EntityHitResult hit, CallbackInfo ci) {
        if (SunRally.contact(this, hit.getEntity())) ci.cancel();
    }

    @Inject(method = "onHitBlock", at = @At("HEAD"), cancellable = true)
    private void exile_compat$shatter(BlockHitResult hit, CallbackInfo ci) {
        if (SunRally.wall(this)) ci.cancel();
    }
}

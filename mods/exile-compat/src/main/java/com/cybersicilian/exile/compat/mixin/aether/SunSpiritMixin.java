package com.cybersicilian.exile.compat.mixin.aether;

import com.cybersicilian.exile.compat.aether.SunSpiritBody;
import com.cybersicilian.exile.compat.aether.SunSpiritFight;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The Aether 1.5.10's Sun Spirit fights as {@link SunSpiritFight} (#733): only an ice crystal driven home after a full
 * rally freezes it (the jar takes any batted-back one), its tick runs the rally and the Last Cold, and its damage taken
 * reads the Last Cold's floor and boost. Tied to the Aether's {@code SunSpirit} by name (not compiled against it); it
 * extends {@link PathfinderMob}, the Spirit's superclass.
 */
@Mixin(targets = "com.aetherteam.aether.entity.monster.dungeon.boss.SunSpirit", remap = false)
abstract class SunSpiritMixin extends PathfinderMob implements SunSpiritBody {
    protected SunSpiritMixin(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    @Shadow
    public abstract boolean isBossFight();

    @Shadow
    public abstract boolean isFrozen();

    @Shadow
    public abstract void setFrozenDuration(int duration);

    @Override
    public boolean exile_compat$fighting() {
        return isBossFight();
    }

    @Override
    public boolean exile_compat$frozen() {
        return isFrozen();
    }

    @Override
    public void exile_compat$freezeFor(int ticks) {
        setFrozenDuration(ticks);
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void exile_compat$fight(CallbackInfo ci) {
        if (!level().isClientSide()) SunSpiritFight.tick(this);
    }

    @Inject(method = "hurt", at = @At("HEAD"), cancellable = true)
    private void exile_compat$onlyDriven(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        if (SunSpiritFight.refuses(this, source)) cir.setReturnValue(false);
    }

    @ModifyVariable(method = "hurt", at = @At("HEAD"), argsOnly = true)
    private float exile_compat$taken(float amount) {
        return SunSpiritFight.taken(this, amount);
    }

    @Inject(method = "hurt", at = @At("RETURN"))
    private void exile_compat$frozen(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        SunSpiritFight.hurtDone(this, source, cir.getReturnValueZ());
    }

    @Inject(method = "reset", at = @At("HEAD"))
    private void exile_compat$reset(CallbackInfo ci) {
        SunSpiritFight.end(this);
    }

    @Inject(method = "die", at = @At("HEAD"))
    private void exile_compat$won(DamageSource source, CallbackInfo ci) {
        SunSpiritFight.end(this);
    }
}

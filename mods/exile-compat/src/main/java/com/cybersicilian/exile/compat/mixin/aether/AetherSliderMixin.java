package com.cybersicilian.exile.compat.mixin.aether;

import com.cybersicilian.exile.compat.aether.SliderBody;
import com.cybersicilian.exile.compat.aether.SliderFight;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The Aether 1.5.10's Slider fights as {@link SliderFight} (#732): the seam rule owns its damage check (the jar's takes
 * any pickaxe-like hit on any face), every slide is drawn as a lane on a tell before it goes, and at a quarter health
 * the Compactor closes the hall. The jar's back-off and up-or-down goals come off; its move, crush and collide goals
 * stay, steered through {@code findTargetPoint}. Tied to the Aether's {@code Slider} by name (not compiled against it);
 * it extends {@link PathfinderMob}, the Slider's superclass.
 */
@Mixin(targets = "com.aetherteam.aether.entity.monster.dungeon.boss.Slider", remap = false)
abstract class AetherSliderMixin extends PathfinderMob implements SliderBody {
    protected AetherSliderMixin(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    @Shadow
    public abstract int getMoveDelay();

    @Shadow
    public abstract void setMoveDelay(int moveDelay);

    @Shadow
    public abstract boolean isBossFight();

    @Override
    public int exile_compat$moveDelay() {
        return getMoveDelay();
    }

    @Override
    public void exile_compat$setMoveDelay(int ticks) {
        setMoveDelay(ticks);
    }

    @Override
    public boolean exile_compat$fighting() {
        return isBossFight();
    }

    @Inject(method = "registerGoals", at = @At("TAIL"))
    private void exile_compat$laneGoals(CallbackInfo ci) {
        this.goalSelector.removeAllGoals(g -> {
            String n = g.getClass().getName();
            return n.endsWith("BackOffAfterAttackGoal") || n.endsWith("SetPathUpOrDownGoal") || n.endsWith("AvoidObstaclesGoal");
        });
    }

    @Inject(method = "customServerAiStep", at = @At("TAIL"))
    private void exile_compat$fight(CallbackInfo ci) {
        SliderFight.tick(this);
    }

    @Inject(method = "findTargetPoint", at = @At("RETURN"), cancellable = true)
    private void exile_compat$lane(CallbackInfoReturnable<Vec3> cir) {
        cir.setReturnValue(SliderFight.targetPoint(this, cir.getReturnValue()));
    }

    @Inject(method = "hurt", at = @At("HEAD"), cancellable = true)
    private void exile_compat$seam(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        if (SliderFight.refuses(this, source)) cir.setReturnValue(false);
    }

    @ModifyVariable(method = "hurt", at = @At("HEAD"), argsOnly = true)
    private float exile_compat$flinch(float amount) {
        return SliderFight.taken(this, amount);
    }

    @Inject(method = "start", at = @At("TAIL"))
    private void exile_compat$arrive(CallbackInfo ci) {
        SliderFight.arrive(this);
    }

    @Inject(method = "reset", at = @At("HEAD"))
    private void exile_compat$reset(CallbackInfo ci) {
        SliderFight.end(this);
    }

    @Inject(method = "die", at = @At("HEAD"))
    private void exile_compat$won(DamageSource source, CallbackInfo ci) {
        SliderFight.end(this);
    }
}

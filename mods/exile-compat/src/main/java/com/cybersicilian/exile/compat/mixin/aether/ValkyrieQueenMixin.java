package com.cybersicilian.exile.compat.mixin.aether;

import com.cybersicilian.exile.compat.aether.QueenFight;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The Aether 1.5.10's Valkyrie Queen fights as {@link QueenFight} (#731): the jar's lunge and damage-led targeting come
 * off her, her tick runs the turn order, lunges and the Tilt, and her damage taken reads the Salute and the parry's
 * stagger. Ordinary valkyries keep the jar's lunge. Tied to the Aether's {@code ValkyrieQueen} by name (not compiled
 * against it); it extends {@link Monster}, an ancestor, for the goal selectors.
 */
@Mixin(targets = "com.aetherteam.aether.entity.monster.dungeon.boss.ValkyrieQueen", remap = false)
abstract class ValkyrieQueenMixin extends Monster {
    @Shadow
    private AABB dungeonBounds;

    protected ValkyrieQueenMixin(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    @Shadow
    public abstract boolean isBossFight();

    @Inject(method = "registerGoals", at = @At("TAIL"))
    private void exile_compat$ourLunge(CallbackInfo ci) {
        QueenFight.retarget(this.goalSelector, this.targetSelector);
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void exile_compat$fight(CallbackInfo ci) {
        if (!level().isClientSide()) QueenFight.tick(this, isBossFight(), dungeonBounds);
    }

    @ModifyVariable(method = "hurt", at = @At("HEAD"), argsOnly = true)
    private float exile_compat$offBalance(float amount) {
        return QueenFight.taken(this, amount);
    }

    @Inject(method = "reset", at = @At("HEAD"))
    private void exile_compat$reset(CallbackInfo ci) {
        QueenFight.end(this);
    }

    @Inject(method = "die", at = @At("HEAD"))
    private void exile_compat$won(CallbackInfo ci) {
        QueenFight.end(this);
    }
}

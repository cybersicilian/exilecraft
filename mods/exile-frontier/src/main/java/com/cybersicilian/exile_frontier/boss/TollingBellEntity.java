package com.cybersicilian.exile_frontier.boss;

import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** A bell broken off the Tolling Ring in its second phase. It flies at you through walls and rings on contact. */
public class TollingBellEntity extends Monster {
    private static final int LIFETIME = 2400;
    /** Entity event for a melee hit (vanilla's own number for it); starts the lunge. */
    private static final byte ATTACK_EVENT = 4;
    private int attackCooldown;

    // Client-side animation states, read by the model.
    public final AnimationState idleAnimation = new AnimationState();
    public final AnimationState lungeAnimation = new AnimationState();

    public TollingBellEntity(EntityType<? extends TollingBellEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
        noPhysics = true;
        xpReward = 0;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 24.0)
                .add(Attributes.ATTACK_DAMAGE, 5.0)
                .add(Attributes.FOLLOW_RANGE, 48.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3);
    }

    @Override
    protected void registerGoals() {
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    @Override
    public void tick() {
        noPhysics = true;
        super.tick();
        if (level().isClientSide) {
            idleAnimation.startIfStopped(tickCount);
        }
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        level().broadcastEntityEvent(this, ATTACK_EVENT);
        return super.doHurtTarget(target);
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == ATTACK_EVENT) {
            lungeAnimation.start(tickCount);
        } else {
            super.handleEntityEvent(id);
        }
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (tickCount > LIFETIME || level().isDay()) {
            discard();
            return;
        }
        if (attackCooldown > 0) {
            attackCooldown--;
        }
        LivingEntity target = getTarget();
        if (target == null || !target.isAlive()) {
            setDeltaMovement(getDeltaMovement().scale(0.8));
            return;
        }
        Vec3 toTarget = target.getEyePosition().subtract(position());
        setDeltaMovement(getDeltaMovement().scale(0.8).add(toTarget.normalize().scale(0.06)));
        if (toTarget.length() < 1.6 && attackCooldown == 0) {
            doHurtTarget(target);
            attackCooldown = 20;
        }
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }
}

package com.cybersicilian.exile_frontier.boss;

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
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * A bell broken off the Tolling Ring in its second phase. It flies at you through walls and rings on contact. Drawn by
 * its GeckoLib model ({@code tolling_bell}): a slow sway as it hunts, and a lunge (draw back, ring forward) as it hits,
 * its mouth lit.
 */
public class TollingBellEntity extends Monster implements GeoEntity {
    private static final int LIFETIME = 2400;
    /** Entity event for a melee hit (vanilla's own number for it); starts the lunge. */
    private static final byte ATTACK_EVENT = 4;
    private int attackCooldown;

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.tolling_bell.idle");
    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    /** Client: when its last lunge began. */
    private int lungeAt = -100;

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
    }

    /** Client: it is lunging, so its mouth lights. */
    public boolean lunging() {
        return tickCount - lungeAt < 12;
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        level().broadcastEntityEvent(this, ATTACK_EVENT);
        return super.doHurtTarget(target);
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == ATTACK_EVENT) {
            lungeAt = tickCount;
            triggerAnim("action", "lunge");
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

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "move", 4, state -> state.setAndContinue(IDLE)));
        controllers.add(BossFx.on(new AnimationController<>(this, "action", 1, state -> PlayState.STOP)
                .triggerableAnim("lunge", RawAnimation.begin().thenPlay("animation.tolling_bell.lunge"))));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }
}

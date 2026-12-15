package com.cybersicilian.exile_frontier.wilds;

import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LeapAtTargetGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * The Hookburr (docs/plans/mob-rosters.md, wave 2; {@code Harpagocarpus saliens}, swarm, Acts 0-2): a seed head the
 * size of a fist that hops at whatever passes. Its verb is <b>cling</b>: each one that latches on slows its target a
 * step more (Slowness, one level a burr, up to {@link #BURRS}), for {@link #CLING} ticks from the last latch. Water
 * washes them off: a burr cannot latch onto someone standing in water, and a dip clears the slowing. Fire takes a
 * burr at once.
 */
public class HookburrEntity extends RingBeast {
    static final int BURRS = 4, CLING = 120;

    public HookburrEntity(EntityType<? extends HookburrEntity> type, Level level) {
        super(type, level, "hookburr", "bristle", "latch");
    }

    public static AttributeSupplier.Builder hookburr() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 4.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, 0.5)
                .add(Attributes.FOLLOW_RANGE, 12.0);
    }

    @Override
    protected BossParts.Spec partSpec() {
        return RingParts.HOOKBURR;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new FloatGoal(this));
        goalSelector.addGoal(2, new LeapAtTargetGoal(this, 0.4F));
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.0, true));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    /** The latch: one more level of slowing, unless its target stands in water. */
    @Override
    public boolean doHurtTarget(Entity target) {
        tell();
        boolean hit = super.doHurtTarget(target);
        if (hit && target instanceof LivingEntity living) latch(living);
        return hit;
    }

    /** True when it latched. */
    boolean latch(LivingEntity target) {
        if (target.isInWater()) {
            target.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
            return false;
        }
        MobEffectInstance held = target.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
        int level = held == null ? 0 : Math.min(BURRS - 1, held.getAmplifier() + 1);
        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, CLING, level), this);
        act();
        return true;
    }

    /** Dry seed: fire takes it at once. */
    @Override
    public void aiStep() {
        super.aiStep();
        if (!level().isClientSide && isOnFire()) hurt(damageSources().onFire(), getMaxHealth());
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.GRASS_HIT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.GRASS_BREAK;
    }
}

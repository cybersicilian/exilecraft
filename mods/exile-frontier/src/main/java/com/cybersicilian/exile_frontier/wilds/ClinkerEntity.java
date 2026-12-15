package com.cybersicilian.exile_frontier.wilds;

import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import java.util.Comparator;
import java.util.EnumSet;
import net.minecraft.core.particles.ParticleTypes;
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
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LeapAtTargetGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * The Clinker (docs/plans/mob-rosters.md, Act 4; {@code Scoriola saliens}, swarm, Acts 4-5): a flake of forge scale
 * that hops. Its verb is <b>scale</b>. A Husk within {@link Mend#SEEK} blocks that is dented or hurt comes first: the
 * Clinker hops onto it and is spent, and the Husk's plate is whole again ({@link CastHuskEntity#rearm}). With no Husk
 * to mend it clings to its target instead and weighs them down (Slowness, one level a flake, up to {@link #FLAKES},
 * for {@link #CLING} ticks from the last). The answers: water (it cannot cling to someone wet, a dip, rain or a
 * splash bottle washes the slowing off, and water hurts the Clinker itself as it does a blaze), and a sweeping or
 * area blow, for they come in sixes with very little health each.
 */
public class ClinkerEntity extends RingBeast implements CastingsFauna.Cast {
    static final int FLAKES = 4, CLING = 120, WASH = 10;

    public ClinkerEntity(EntityType<? extends ClinkerEntity> type, Level level) {
        super(type, level, "clinker", "hop", "cling");
    }

    public static AttributeSupplier.Builder clinker() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 4.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, 0.5)
                .add(Attributes.FOLLOW_RANGE, 12.0);
    }

    @Override
    protected BossParts.Spec partSpec() {
        return CastingsParts.CLINKER;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new Mend(this));
        goalSelector.addGoal(2, new LeapAtTargetGoal(this, 0.4F));
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.0, true));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    /** Hot scale: water and rain hurt it, and so does a splash bottle of water (all vanilla's own rule). */
    @Override
    public boolean isSensitiveToWater() {
        return true;
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        tell();
        boolean hit = super.doHurtTarget(target);
        if (hit && target instanceof LivingEntity living) cling(living);
        return hit;
    }

    /** One more level of slowing, unless its target is wet. True when it clung. */
    boolean cling(LivingEntity target) {
        if (target.isInWaterOrRain()) {
            target.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
            return false;
        }
        MobEffectInstance held = target.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
        int level = held == null ? 0 : Math.min(FLAKES - 1, held.getAmplifier() + 1);
        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, CLING, level), this);
        act();
        return true;
    }

    /** Every {@link #WASH} ticks: a target that has got wet is washed clean. */
    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide || tickCount % WASH != 0) return;
        LivingEntity target = getTarget();
        if (target != null && target.isInWaterOrRain() && target.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)) {
            target.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
            puff(ParticleTypes.SPLASH, target.position().add(0.0, 0.5, 0.0), 12, 0.3);
        }
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.CHAIN_HIT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.CHAIN_BREAK;
    }

    /**
     * <b>Mend.</b> It looks (one tick in {@link #LOOK}) for the nearest Cast Husk within {@link #SEEK} blocks that is
     * dented or hurt, hops to it, and on touching it becomes its plate: the Husk is re-armed and the Clinker is gone.
     */
    static final class Mend extends Goal {
        static final int LOOK = 5;
        static final double SEEK = 8.0, TOUCH = 1.2;
        private final ClinkerEntity clinker;
        private @Nullable CastHuskEntity husk;

        Mend(ClinkerEntity clinker) {
            this.clinker = clinker;
            setFlags(EnumSet.of(Flag.MOVE, Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            if (clinker.getRandom().nextInt(LOOK) != 0) return false;
            husk = clinker.level().getEntitiesOfClass(CastHuskEntity.class, clinker.getBoundingBox().inflate(SEEK),
                    CastHuskEntity::needsPlate).stream().min(Comparator.comparingDouble(h -> clinker.distanceToSqr(h))).orElse(null);
            return husk != null;
        }

        @Override
        public boolean canContinueToUse() {
            return husk != null && husk.needsPlate() && clinker.isAlive();
        }

        @Override
        public void tick() {
            if (husk == null) return;
            if (clinker.getNavigation().isDone() || clinker.tickCount % 10 == 0) clinker.getNavigation().moveTo(husk, 1.2);
            if (clinker.distanceTo(husk) > TOUCH + husk.getBbWidth() * 0.5F) return;
            husk.rearm();
            clinker.puff(ParticleTypes.CRIT, husk.position().add(0.0, husk.getBbHeight() * 0.6, 0.0), 8, 0.3);
            clinker.discard();
            husk = null;
        }

        @Override
        public void stop() {
            husk = null;
        }
    }
}

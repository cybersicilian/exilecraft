package com.cybersicilian.exile_frontier.wilds;

import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomFlyingGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * The two birds that wear the Gleaner's shape (docs/plans/mob-rosters.md, wave 2):
 * <ul>
 *   <li><b>Gallows Bird</b> ({@code Spicilegus patibuli}, skirmisher, Acts 1-3): <b>scavenge</b>. Meat left lying
 *   ({@link RingFauna#CARRION}) draws it before you do; it lands, pecks, and the stack is gone ({@link Scavenge}).
 *   With no meat about it swoops at you.</li>
 *   <li><b>Strix</b> ({@code Strix vocatrix}, skirmisher, Acts 2-4): <b>call</b>. It hangs out of reach and
 *   screeches; whoever it screeched at glows, and every monster in earshot turns on them ({@link Call}).</li>
 * </ul>
 */
public class CarrionBirdEntity extends RingBeast {
    private Goal verb;

    public CarrionBirdEntity(EntityType<? extends CarrionBirdEntity> type, Level level) {
        super(type, level, "gleaner", type == RingFauna.STRIX.get() ? "flush" : "peck",
                type == RingFauna.STRIX.get() ? "peck" : "flush");
        takeWing();
    }

    public static AttributeSupplier.Builder gallowsBird() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 18.0)
                .add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.FLYING_SPEED, 0.6)
                .add(Attributes.ATTACK_DAMAGE, 3.0)
                .add(Attributes.FOLLOW_RANGE, 28.0);
    }

    public static AttributeSupplier.Builder strix() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 20.0)
                .add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.FLYING_SPEED, 0.6)
                .add(Attributes.ATTACK_DAMAGE, 3.0)
                .add(Attributes.FOLLOW_RANGE, 32.0);
    }

    public boolean calls() {
        return getType() == RingFauna.STRIX.get();
    }

    Goal verb() {
        return verb;
    }

    @Override
    protected BossParts.Spec partSpec() {
        return calls() ? RingParts.STRIX : RingParts.GALLOWS_BIRD;
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return wingNavigation(this, level);
    }

    @Override
    protected void registerGoals() {
        if (getType() == RingFauna.STRIX.get()) {
            verb = new Call(this);
            goalSelector.addGoal(2, verb);
        } else {
            verb = new Scavenge(this);
            goalSelector.addGoal(2, verb);
            goalSelector.addGoal(3, new Swoop(this));
        }
        goalSelector.addGoal(5, new WaterAvoidingRandomFlyingGoal(this, 0.8));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return calls() ? SoundEvents.PHANTOM_AMBIENT : SoundEvents.PARROT_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.PARROT_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.PARROT_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return 0.5F;
    }

    /**
     * <b>Scavenge.</b> The nearest stack of meat lying within {@link #SCENT} blocks: it flies to it, pecks for
     * {@link #PECK} ticks (the tell: hit it and it goes up), then eats up to {@link #BITE} of the stack and is healed.
     */
    static final class Scavenge extends Goal {
        static final int PECK = 30, BITE = 4;
        static final double SCENT = 16.0;
        private final CarrionBirdEntity bird;
        private @Nullable ItemEntity meal;
        private int peck;

        Scavenge(CarrionBirdEntity bird) {
            this.bird = bird;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (bird.getRandom().nextInt(10) != 0) return false;
            List<ItemEntity> lying = bird.level().getEntitiesOfClass(ItemEntity.class, bird.getBoundingBox().inflate(SCENT),
                    item -> item.isAlive() && item.getItem().is(RingFauna.CARRION));
            meal = lying.stream().min((a, b) -> Double.compare(a.distanceToSqr(bird), b.distanceToSqr(bird))).orElse(null);
            return meal != null;
        }

        @Override
        public boolean canContinueToUse() {
            return meal != null && meal.isAlive() && bird.hurtTime == 0;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            peck = 0;
        }

        @Override
        public void tick() {
            if (meal == null) return;
            bird.flyTo(meal.position().add(0.0, 0.2, 0.0), 1.2);
            if (bird.distanceTo(meal) > 1.5) return;
            if (peck == 0) bird.tell();
            if (++peck < PECK) return;
            meal.getItem().shrink(BITE);
            if (meal.getItem().isEmpty()) meal.discard();
            bird.heal(4.0F);
            bird.playSound(SoundEvents.GENERIC_EAT, 1.0F, 0.8F);
            meal = null;
        }

        @Override
        public void stop() {
            meal = null;
        }
    }

    /**
     * <b>Call.</b> It keeps {@link #HEIGHT} blocks over its target. Every {@link #REST} ticks it hangs still and
     * screeches for {@link #TELL} ticks (the tell: a blow or a broken line of sight stops it), and then its target
     * glows for {@link #MARK} ticks and every monster within {@link #EARSHOT} blocks of the Strix turns on them.
     */
    static final class Call extends Goal {
        static final int TELL = 30, REST = 300, MARK = 400;
        static final double HEIGHT = 7.0, EARSHOT = 24.0;
        private final CarrionBirdEntity bird;
        private int tell, rest;

        Call(CarrionBirdEntity bird) {
            this.bird = bird;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = bird.getTarget();
            return target != null && target.isAlive();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            LivingEntity target = bird.getTarget();
            if (target == null) return;
            bird.getLookControl().setLookAt(target);
            if (tell > 0) {
                if (bird.hurtTime > 0 || !bird.hasLineOfSight(target)) {
                    tell = 0;
                    rest = REST / 3;
                } else if (--tell == 0) {
                    call(target);
                }
                return;
            }
            double turn = bird.tickCount * 0.05;
            bird.flyTo(target.position().add(Math.cos(turn) * 4.0, HEIGHT, Math.sin(turn) * 4.0), 1.0);
            if (rest > 0) {
                rest--;
            } else if (bird.hasLineOfSight(target)) {
                tell = TELL;
                bird.tell();
                bird.playSound(SoundEvents.PHANTOM_SWOOP, 3.0F, 0.5F);
            }
        }

        /** The screech lands. */
        void call(LivingEntity target) {
            bird.act();
            bird.playSound(SoundEvents.PHANTOM_BITE, 4.0F, 0.4F);
            target.addEffect(new MobEffectInstance(MobEffects.GLOWING, MARK), bird);
            for (Monster near : bird.level().getEntitiesOfClass(Monster.class, bird.getBoundingBox().inflate(EARSHOT),
                    m -> m != bird && m.isAlive() && m.getTarget() == null)) {
                near.setTarget(target);
            }
            rest = REST;
        }
    }
}

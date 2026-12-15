package com.cybersicilian.exile_frontier.wilds;

import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import java.util.EnumSet;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * The Soot Chanter (docs/plans/mob-rosters.md, wave 4; {@code Pyrosaura cantrix}, skirmisher, Acts 5-7): a black
 * salamander with a red throat that fights no one. Its verb is <b>stoke</b>: it keeps {@link #SHY} blocks off,
 * rears (its pose) and chants, and while the chant holds every other monster within {@link Stoke#RING} blocks is
 * stoked ({@link #stoke}): Speed and Strength, renewed each second, with flame on them. It needs no line of sight,
 * so it chants from behind a wall and must be hunted down. The answers: any blow, a snowball included, chokes the
 * chant for {@link #HUSH} ticks; or kill it first. Crowd it and it backs away instead of chanting.
 */
public class SootChanterEntity extends RingBeast {
    static final int HUSH = 100;
    static final float SHY = 6.0F;
    private int hush;

    public SootChanterEntity(EntityType<? extends SootChanterEntity> type, Level level) {
        super(type, level, "cinder_salamander", "draw", "choke");
    }

    public static AttributeSupplier.Builder sootChanter() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 24.0)
                .add(Attributes.MOVEMENT_SPEED, 0.27)
                .add(Attributes.ATTACK_DAMAGE, 2.0)
                .add(Attributes.FOLLOW_RANGE, 24.0);
    }

    /** Whether the chant holds now (its pose): the renderer rears it, throat out. */
    public boolean chanting() {
        return posed();
    }

    @Override
    protected BossParts.Spec partSpec() {
        return CinderParts.SOOT_CHANTER;
    }

    /** The chant is a goal, so the pose must not stop its goals. */
    @Override
    boolean stillWhilePosed() {
        return false;
    }

    @Override
    public boolean isSensitiveToWater() {
        return true;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new FloatGoal(this));
        goalSelector.addGoal(2, new AvoidEntityGoal<>(this, Player.class, SHY, 1.0, 1.3));
        goalSelector.addGoal(3, new Stoke(this));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide) return;
        if (hush > 0) hush--;
        if (posed() && getTarget() == null) setPosed(false); // loaded mid-chant
    }

    /** Any blow that lands chokes the chant. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hit = super.hurt(source, amount);
        if (hit && !level().isClientSide) {
            if (posed()) {
                act();
                playSound(SoundEvents.FIRE_EXTINGUISH, 1.0F, 0.8F);
            }
            hush = HUSH;
        }
        return hit;
    }

    /** One beat of the chant: every other monster in the ring but a Chanter is stoked. Returns how many. */
    int stoke() {
        int stoked = 0;
        for (Monster near : level().getEntitiesOfClass(Monster.class, getBoundingBox().inflate(Stoke.RING),
                m -> m != this && m.isAlive() && !(m instanceof SootChanterEntity))) {
            near.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, Stoke.LASTS, 0), this);
            near.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, Stoke.LASTS, 0), this);
            puff(ParticleTypes.FLAME, near.position().add(0.0, near.getBbHeight() * 0.5, 0.0), 6, near.getBbWidth() * 0.5);
            stoked++;
        }
        playSound(SoundEvents.BLAZE_BURN, 1.5F, 0.6F);
        puff(ParticleTypes.SMALL_FLAME, position().add(0.0, getBbHeight() + 0.3, 0.0), 3, 0.2);
        return stoked;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.BLAZE_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.BLAZE_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return 1.5F;
    }

    /**
     * <b>Stoke.</b> With a target (seen or not) and no hush on it, it stands, draws breath for {@link #DRAW} ticks
     * and then chants: a beat every {@link #BEAT} ticks, each stoking the ring for {@link #LASTS} ticks, so the
     * stoking ends two seconds after the chant does. A blow, or a player within its shy distance, ends the chant.
     */
    static final class Stoke extends Goal {
        static final int DRAW = 20, BEAT = 20, LASTS = 40;
        static final double RING = 10.0;
        private final SootChanterEntity chanter;
        private int wait;

        Stoke(SootChanterEntity chanter) {
            this.chanter = chanter;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = chanter.getTarget();
            return chanter.hush <= 0 && target != null && target.isAlive();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            wait = DRAW;
            chanter.getNavigation().stop();
            chanter.setPosed(true);
            chanter.tell();
            chanter.playSound(SoundEvents.BLAZE_AMBIENT, 1.0F, 0.5F);
        }

        @Override
        public void tick() {
            chanter.getNavigation().stop();
            LivingEntity target = chanter.getTarget();
            if (target != null) chanter.getLookControl().setLookAt(target);
            if (--wait <= 0) {
                chanter.stoke();
                wait = BEAT;
            }
        }

        @Override
        public void stop() {
            chanter.setPosed(false);
        }
    }
}

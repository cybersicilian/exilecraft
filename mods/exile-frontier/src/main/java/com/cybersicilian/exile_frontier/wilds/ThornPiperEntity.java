package com.cybersicilian.exile_frontier.wilds;

import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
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
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The Thorn Piper (docs/plans/mob-rosters.md, wave 3; {@code Laqueovitis fistulans}, skirmisher, Acts 3-4): the
 * Strangler's walking pod, a seed case on two root feet with a hollow stem for a snout. Its verb is <b>dart</b>
 * ({@link Dart}): it puffs up, then spits a thorn in a straight line. Each thorn that lands slows more, and the
 * third makes its target drop what they hold, at their feet. The count is the Slowness itself ({@link #prick}), so
 * it runs out in {@link #STICK} ticks and milk clears it.
 * <p>Answers: cover or a raised shield stops a thorn (the thorn flies straight, and the puff gives {@link Dart#TELL}
 * ticks to step behind something); or close the distance, since it cannot spit within {@link #NEAR} blocks and
 * only backs away.
 */
public class ThornPiperEntity extends RingBeast {
    static final int DARTS = 3, STICK = 160, FUMBLE = 40;
    static final float NEAR = 5.0F;
    private Dart verb;

    public ThornPiperEntity(EntityType<? extends ThornPiperEntity> type, Level level) {
        super(type, level, "thorn_piper", "puff", "spit");
    }

    public static AttributeSupplier.Builder thornPiper() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 14.0)
                .add(Attributes.MOVEMENT_SPEED, 0.28)
                .add(Attributes.ATTACK_DAMAGE, 2.0)
                .add(Attributes.FOLLOW_RANGE, 24.0);
    }

    Dart verb() {
        return verb;
    }

    @Override
    protected BossParts.Spec partSpec() {
        return CanopyParts.THORN_PIPER;
    }

    @Override
    protected void registerGoals() {
        verb = new Dart(this);
        goalSelector.addGoal(1, new FloatGoal(this));
        goalSelector.addGoal(2, new AvoidEntityGoal<>(this, Player.class, NEAR, 1.0, 1.3));
        goalSelector.addGoal(3, verb);
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    /**
     * A thorn in {@code target}: Slowness one level deeper than they have, up to level {@link #DARTS}, for
     * {@link #STICK} ticks; at the last level they {@link #fumble}. Returns the level given (1 to {@link #DARTS}).
     */
    int prick(LivingEntity target) {
        MobEffectInstance had = target.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
        int level = had == null ? 0 : Math.min(had.getAmplifier() + 1, DARTS - 1);
        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, STICK, level), this);
        if (level >= DARTS - 1) fumble(target);
        return level + 1;
    }

    /** The main-hand stack falls at {@code target}'s feet, whole, and cannot be picked up for {@link #FUMBLE} ticks. */
    void fumble(LivingEntity target) {
        ItemStack held = target.getMainHandItem();
        if (held.isEmpty()) return;
        ItemStack dropped = held.copy();
        target.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        ItemEntity lying = target.spawnAtLocation(dropped);
        if (lying != null) lying.setPickUpDelay(FUMBLE);
        target.playSound(SoundEvents.ITEM_PICKUP, 0.8F, 0.5F);
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.NOTE_BLOCK_FLUTE.value();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.BAMBOO_HIT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.BAMBOO_BREAK;
    }

    /**
     * <b>Dart.</b> With its target further than {@link ThornPiperEntity#NEAR} blocks it walks to within
     * {@link #RANGE} blocks and a clear line, stands, and puffs for {@link #TELL} ticks (a flute note that climbs).
     * Then the thorn goes, a straight line of sparks, no arc and no entity: a block in the way takes it, and so
     * does a raised shield (it is a plain blow from where the Piper stands, so vanilla's own shield rule applies).
     * One that lands {@link ThornPiperEntity#prick pricks}. It waits {@link #REST} ticks between thorns.
     */
    static final class Dart extends Goal {
        static final int TELL = 30, REST = 40;
        static final double RANGE = 14.0;
        private final ThornPiperEntity piper;
        private int wait, rest;

        Dart(ThornPiperEntity piper) {
            this.piper = piper;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = piper.getTarget();
            return target != null && target.isAlive() && piper.distanceTo(target) > NEAR;
        }

        @Override
        public boolean canContinueToUse() {
            LivingEntity target = piper.getTarget();
            return target != null && target.isAlive() && (wait > 0 || piper.distanceTo(target) > NEAR);
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            LivingEntity target = piper.getTarget();
            if (target == null) return;
            piper.face(target.getEyePosition());
            if (wait > 0) {
                piper.getNavigation().stop();
                if (wait % 10 == 0) piper.playSound(SoundEvents.NOTE_BLOCK_FLUTE.value(), 1.5F, 2.0F - wait / (float) TELL);
                if (--wait == 0) {
                    loose(target);
                    rest = REST;
                }
            } else if (rest > 0) {
                rest--;
            } else if (piper.distanceTo(target) <= RANGE && piper.hasLineOfSight(target)) {
                wait = TELL;
                piper.tell();
            } else if (piper.getNavigation().isDone()) {
                piper.getNavigation().moveTo(target, 1.0);
            }
        }

        /** The thorn: a straight line from its snout to {@code target}. True when it landed. */
        boolean loose(LivingEntity target) {
            Level level = piper.level();
            Vec3 from = piper.getEyePosition(), to = target.getBoundingBox().getCenter();
            BlockHitResult hit = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, piper));
            Vec3 end = hit.getLocation(), step = end.subtract(from);
            double length = step.length();
            piper.act();
            piper.playSound(SoundEvents.ARROW_SHOOT, 1.0F, 1.6F);
            for (double d = 1.0; d < length; d += 0.5) piper.puff(ParticleTypes.CRIT, from.add(step.scale(d / length)), 1, 0.0);
            if (hit.getType() != HitResult.Type.MISS || length > RANGE + 2.0) {
                level.playSound(null, BlockPos.containing(end), SoundEvents.ARROW_HIT, SoundSource.HOSTILE, 1.0F, 1.2F);
                return false;
            }
            if (!piper.strike(target, 1.0F)) return false;
            piper.prick(target);
            return true;
        }

        @Override
        public void stop() {
            wait = 0;
        }
    }
}

package com.cybersicilian.exile_frontier.wilds;

import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;

/**
 * The Icebreaker (docs/plans/mob-rosters.md, Act 3; {@code Glacifragus cornutus}, bruiser, Acts 3-5): a heavy
 * horned beast of the pack ice. Its verb is <b>shatter</b>: it paws the ice, charges the spot where its target stood,
 * and the sea ice there breaks back to water ({@link Shatter}), with whoever was on it. It charges only someone
 * standing on thin ice ({@link RimekinFauna#ICEBREAKER_ICE}). The answers: fight it on stone, snow, packed ice or
 * anything else that is not thin ice, or break its horns ({@link RimekinParts#HORNS}) and it cannot charge.
 */
public class IcebreakerEntity extends RingBeast {
    private Shatter verb;

    public IcebreakerEntity(EntityType<? extends IcebreakerEntity> type, Level level) {
        super(type, level, "icebreaker", "paw", "ram");
    }

    public static AttributeSupplier.Builder icebreaker() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 80.0)
                .add(Attributes.MOVEMENT_SPEED, 0.24)
                .add(Attributes.ATTACK_DAMAGE, 8.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.6)
                .add(Attributes.FOLLOW_RANGE, 24.0);
    }

    Shatter verb() {
        return verb;
    }

    @Override
    protected BossParts.Spec partSpec() {
        return RimekinParts.ICEBREAKER;
    }

    @Override
    protected void registerGoals() {
        verb = new Shatter(this);
        goalSelector.addGoal(1, new FloatGoal(this));
        goalSelector.addGoal(2, verb);
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.0, true));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.POLAR_BEAR_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.POLAR_BEAR_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.POLAR_BEAR_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return 0.6F;
    }

    /**
     * <b>Shatter.</b> With its target in sight {@link #NEAR} to {@link #FAR} blocks off and standing on thin ice, it
     * paws for {@link #TELL} ticks facing the spot, then runs at it at {@link #SPEED} times its walk for up to
     * {@link #RUN} ticks. Where it arrives it strikes everyone within {@link #REACH} blocks at {@link #WEIGHT} times
     * its blow, and every thin-ice block within {@link #BREAK} blocks of the spot that has water under it breaks to
     * water. Ice over land, packed ice and blue ice hold, and nothing breaks where mob griefing is off. It rests
     * {@link #REST} ticks.
     */
    static final class Shatter extends Goal {
        static final int TELL = 25, RUN = 40, REST = 160, BREAK = 2;
        static final double NEAR = 4.0, FAR = 14.0, SPEED = 2.2, REACH = 2.5;
        static final float WEIGHT = 1.5F;
        private final IcebreakerEntity breaker;
        private Vec3 spot = Vec3.ZERO;
        private int wait, run, rest;

        Shatter(IcebreakerEntity breaker) {
            this.breaker = breaker;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        /** Whether {@code at} is thin ice floating on water: what the charge breaks. */
        static boolean breaks(Level level, BlockPos at) {
            return level.getBlockState(at).is(RimekinFauna.ICEBREAKER_ICE) && level.getFluidState(at.below()).is(FluidTags.WATER);
        }

        @Override
        public boolean canUse() {
            if (rest > 0) {
                rest -= 2; // canUse runs every other tick
                return false;
            }
            LivingEntity target = breaker.getTarget();
            if (target == null || !target.isAlive() || breaker.broken(RimekinParts.HORNS)) return false;
            double far = breaker.distanceTo(target);
            return far >= NEAR && far <= FAR && target.onGround() && breaker.hasLineOfSight(target)
                    && breaker.level().getBlockState(target.getOnPos()).is(RimekinFauna.ICEBREAKER_ICE);
        }

        @Override
        public boolean canContinueToUse() {
            return (wait > 0 || run > 0) && breaker.isAlive() && !breaker.broken(RimekinParts.HORNS);
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            wait = TELL;
            run = 0;
            spot = breaker.getTarget() == null ? breaker.position() : breaker.getTarget().position();
            breaker.getNavigation().stop();
            breaker.tell();
            breaker.playSound(SoundEvents.GOAT_PREPARE_RAM, 2.0F, 0.5F);
        }

        @Override
        public void tick() {
            breaker.getNavigation().stop();
            breaker.face(spot);
            if (wait > 0) {
                if (--wait == 0) run = RUN;
                return;
            }
            breaker.getMoveControl().setWantedPosition(spot.x, spot.y, spot.z, SPEED);
            if (--run <= 0 || breaker.position().distanceToSqr(spot) <= 2.25) ram();
        }

        /** The charge lands on the spot. Returns how many blocks of ice broke. */
        int ram() {
            Level level = breaker.level();
            int broke = 0;
            run = 0;
            rest = REST;
            breaker.act();
            breaker.playSound(SoundEvents.GOAT_RAM_IMPACT, 2.0F, 0.5F);
            for (Player near : breaker.playersNear(breaker.position(), REACH, 2.0)) breaker.strike(near, WEIGHT);
            if (!EventHooks.canEntityGrief(level, breaker)) return 0;
            BlockPos under = BlockPos.containing(spot.x, spot.y - 0.2, spot.z);
            for (BlockPos at : BlockPos.betweenClosed(under.offset(-BREAK, 0, -BREAK), under.offset(BREAK, 0, BREAK))) {
                if (at.distSqr(under) > BREAK * BREAK + 1 || !breaks(level, at)) continue;
                BlockState ice = level.getBlockState(at);
                level.levelEvent(2001, at, Block.getId(ice)); // the block-break crack and particles
                level.setBlockAndUpdate(at, Blocks.WATER.defaultBlockState());
                broke++;
            }
            if (broke > 0) level.playSound(null, under, SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 2.0F, 0.6F);
            return broke;
        }

        @Override
        public void stop() {
            wait = 0;
            run = 0;
            if (rest <= 0) rest = REST / 2;
        }
    }
}

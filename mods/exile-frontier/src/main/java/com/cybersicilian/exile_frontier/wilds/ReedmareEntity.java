package com.cybersicilian.exile_frontier.wilds;

import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import java.util.EnumSet;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Reedmare (docs/plans/mob-rosters.md, wave 2; {@code Arundequus fluvialis}, the Tolling Ring's rare spawn, Acts
 * 1-3): a grey horse standing quiet at the bank, after the kelpie. It goes for no one. Its verb is <b>drag</b>:
 * touch it and you are on its back and cannot get down (its pose; {@link RingFauna} refuses the dismount), and it
 * makes for the nearest deep water and stands on the bottom ({@link Drag}). It lets go after {@link Drag#HOLD}
 * ticks, or when its mane ({@link RingParts#MANE}) is broken, which a rider can reach. Leave it be and it is only a
 * horse; strike it from the bank and it fights like one.
 */
public class ReedmareEntity extends RingBeast {
    private Drag verb;

    public ReedmareEntity(EntityType<? extends ReedmareEntity> type, Level level) {
        super(type, level, "reedmare", "bow", "bolt");
        setPathfindingMalus(PathType.WATER, 0.0F);
    }

    public static AttributeSupplier.Builder reedmare() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 80.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, 6.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.5)
                .add(Attributes.FOLLOW_RANGE, 24.0);
    }

    Drag verb() {
        return verb;
    }

    /** Whether it holds a rider now. */
    public boolean holding() {
        return posed() && isVehicle();
    }

    /** Carrying, it runs. */
    @Override
    boolean stillWhilePosed() {
        return false;
    }

    @Override
    protected BossParts.Spec partSpec() {
        return RingParts.REEDMARE;
    }

    @Override
    protected void registerGoals() {
        verb = new Drag(this);
        goalSelector.addGoal(1, verb);
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.2, true));
        goalSelector.addGoal(5, new RandomStrollGoal(this, 0.6));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 10.0F));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
    }

    /** A hand on it is enough. */
    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (level().isClientSide) return InteractionResult.SUCCESS;
        if (isVehicle() || broken(RingParts.MANE) || getTarget() != null) return InteractionResult.PASS;
        take(player);
        return InteractionResult.SUCCESS;
    }

    /** Takes {@code player} onto its back and bolts. */
    void take(Player player) {
        if (!player.startRiding(this, true)) return;
        setPosed(true);
        act();
        playSound(SoundEvents.HORSE_ANGRY, 1.5F, 0.7F);
    }

    /** Lets its rider down. */
    void release() {
        setPosed(false);
        ejectPassengers();
    }

    @Override
    protected void onPartBroken(String zone, Vec3 at, @Nullable DamageSource source) {
        if (zone.equals(RingParts.MANE)) release();
    }

    /** It bows its head to whoever comes close, now and then: the invitation. */
    @Override
    public void aiStep() {
        super.aiStep();
        if (!level().isClientSide && posed() && !isVehicle()) setPosed(false); // its rider is gone
        if (!level().isClientSide && !posed() && getTarget() == null && tickCount % 80 == 0
                && level().getNearestPlayer(this, 6.0) != null) {
            tell();
        }
    }

    // Breathing under water comes from minecraft:can_breathe_under_water (LivingEntity.canBreatheUnderwater is final).

    @Override
    public boolean dismountsUnderwater() {
        return false;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.HORSE_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.HORSE_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.HORSE_DEATH;
    }

    /**
     * <b>Drag.</b> With a rider held it runs for the nearest water at least two deep within {@link #SEEK} blocks and
     * walks in; on the bottom it stands. After {@link #HOLD} ticks from the mount it lets the rider go. With no deep
     * water in reach it only runs, and the rider has been taken for a hard ride.
     */
    static final class Drag extends Goal {
        static final int HOLD = 300, SEEK = 24;
        private final ReedmareEntity mare;
        private @Nullable BlockPos pool;
        private int held;

        Drag(ReedmareEntity mare) {
            this.mare = mare;
            setFlags(EnumSet.of(Flag.MOVE, Flag.JUMP));
        }

        /** The nearest water two deep or more round the mare, if any. */
        Optional<BlockPos> deepWater() {
            Level level = mare.level();
            return BlockPos.findClosestMatch(mare.blockPosition(), SEEK, 8, at -> level.getFluidState(at).is(FluidTags.WATER)
                    && level.getFluidState(at.below()).is(FluidTags.WATER));
        }

        @Override
        public boolean canUse() {
            return mare.holding();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            held = 0;
            pool = deepWater().map(BlockPos::below).orElse(null);
        }

        @Override
        public void tick() {
            if (++held >= HOLD) {
                mare.release();
                return;
            }
            if (pool != null) {
                mare.getNavigation().moveTo(pool.getX() + 0.5, pool.getY(), pool.getZ() + 0.5, 1.8);
                if (mare.isInWater()) mare.setDeltaMovement(mare.getDeltaMovement().add(0.0, -0.04, 0.0));
            } else if (mare.getNavigation().isDone()) {
                Vec3 on = mare.position().add(mare.getLookAngle().multiply(12.0, 0.0, 12.0));
                mare.getNavigation().moveTo(on.x, on.y, on.z, 1.8);
            }
        }

        @Override
        public void stop() {
            pool = null;
        }
    }
}

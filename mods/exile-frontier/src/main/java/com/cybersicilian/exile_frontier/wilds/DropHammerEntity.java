package com.cybersicilian.exile_frontier.wilds;

import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * The Drop Hammer (docs/plans/mob-rosters.md, Act 4; {@code Malleator cadens}, the Sunken Foundry's rare spawn,
 * Acts 4-6): two iron posts and the great block that rides between them, walking. Its verb is <b>stamp</b>
 * ({@link Stamp}): it lifts its ram, goes up, and comes down like a dropped anvil on the spot where its target stood
 * when the ram went up. Then it sits driven into the floor (its pose) for {@link #STUCK} ticks, and blows on it then
 * count {@link #OPEN} times over. The answers: a roof (it needs {@link Stamp#CLEAR} clear blocks over its head and
 * over yours, so a low passage or a block set overhead stops the stamp), stepping off the mark and hitting it while
 * it is stuck, or its {@link CastingsParts#RAM} broken.
 */
public class DropHammerEntity extends RingBeast implements CastingsFauna.Cast {
    static final int STUCK = 60;
    static final float OPEN = 1.5F;
    private Stamp verb;
    private int stuck;

    public DropHammerEntity(EntityType<? extends DropHammerEntity> type, Level level) {
        super(type, level, "drop_hammer", "rear", "slam");
    }

    public static AttributeSupplier.Builder dropHammer() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 140.0)
                .add(Attributes.MOVEMENT_SPEED, 0.2)
                .add(Attributes.ATTACK_DAMAGE, 9.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.FOLLOW_RANGE, 32.0);
    }

    Stamp verb() {
        return verb;
    }

    /** Whether it sits driven into the floor after a stamp. The renderer sinks it then. */
    public boolean stuck() {
        return posed();
    }

    @Override
    protected BossParts.Spec partSpec() {
        return CastingsParts.DROP_HAMMER;
    }

    @Override
    protected void registerGoals() {
        verb = new Stamp(this);
        goalSelector.addGoal(1, new FloatGoal(this));
        goalSelector.addGoal(2, verb);
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.0, true));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    /** Whether the {@code clear} blocks over the head of something {@code tall} standing at {@code feet} are open. */
    static boolean open(Level level, BlockPos feet, int tall, int clear) {
        for (int up = tall; up < tall + clear; up++) {
            BlockPos at = feet.above(up);
            if (!level.getBlockState(at).getCollisionShape(level, at).isEmpty()) return false;
        }
        return true;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return super.hurt(source, !level().isClientSide && posed() ? amount * OPEN : amount);
    }

    /** It is built to fall. */
    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!level().isClientSide && posed() && --stuck <= 0) setPosed(false);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Stuck", stuck);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        stuck = tag.getInt("Stuck");
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.CHAIN_STEP;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.ANVIL_HIT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.ANVIL_DESTROY;
    }

    @Override
    public float getVoicePitch() {
        return 0.6F;
    }

    /**
     * <b>Stamp.</b> On the ground, with its target in sight between {@link #NEAR} and {@link #SIGHT} blocks and open
     * air over both, it lifts its ram for {@link #TELL} ticks while sparks show the mark (where the target stands as
     * the ram goes up). Then it leaps, {@link #FLIGHT} ticks in the air, and lands on the mark: {@link #WEIGHT} times
     * its blow on every player within {@link #RADIUS} blocks. It breaks no blocks. Then it is stuck, and rests
     * {@link #REST} ticks before the next.
     */
    static final class Stamp extends Goal {
        static final int TELL = 30, FLIGHT = 20, REST = 200, CLEAR = 4;
        static final double SIGHT = 12.0, NEAR = 3.0, RADIUS = 2.5;
        static final float WEIGHT = 2.0F;
        private final DropHammerEntity hammer;
        private Vec3 mark = Vec3.ZERO;
        private int wait, air, rest;

        Stamp(DropHammerEntity hammer) {
            this.hammer = hammer;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            if (rest > 0) {
                rest -= 2; // canUse runs every other tick
                return false;
            }
            LivingEntity target = hammer.getTarget();
            if (target == null || !target.isAlive() || hammer.posed() || !hammer.onGround()
                    || hammer.broken(CastingsParts.RAM)) {
                return false;
            }
            double far = hammer.distanceTo(target);
            int tall = (int) Math.ceil(hammer.getBbHeight());
            return far >= NEAR && far <= SIGHT && hammer.hasLineOfSight(target)
                    && open(hammer.level(), hammer.blockPosition(), tall, CLEAR)
                    && open(hammer.level(), target.blockPosition(), tall, CLEAR);
        }

        @Override
        public boolean canContinueToUse() {
            return hammer.isAlive() && (air > 0 || wait > 0 && !hammer.broken(CastingsParts.RAM));
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            LivingEntity target = hammer.getTarget();
            mark = target == null ? hammer.position() : target.position();
            wait = TELL;
            air = 0;
            hammer.getNavigation().stop();
            hammer.tell();
            hammer.playSound(SoundEvents.CHAIN_PLACE, 2.0F, 0.5F);
        }

        @Override
        public void tick() {
            hammer.getNavigation().stop();
            if (air > 0) {
                if (++air > 5 && hammer.onGround() || air > FLIGHT * 3) land();
                return;
            }
            hammer.face(mark);
            if (wait % 5 == 0) hammer.puff(ParticleTypes.CRIT, mark.add(0.0, 0.1, 0.0), 10, RADIUS * 0.5);
            if (--wait <= 0) {
                hammer.act();
                hammer.leapTo(mark, FLIGHT);
                air = 1;
            }
        }

        /** It comes down: the blow, and then it is stuck. */
        void land() {
            air = 0;
            rest = REST;
            Vec3 at = hammer.position();
            for (Player hit : hammer.playersNear(at, RADIUS, 2.0)) hammer.strike(hit, WEIGHT);
            hammer.playSound(SoundEvents.ANVIL_LAND, 1.5F, 0.6F);
            hammer.puff(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.IRON_BLOCK.defaultBlockState()), at, 30, RADIUS * 0.5);
            hammer.stuck = STUCK;
            hammer.setPosed(true);
        }

        @Override
        public void stop() {
            wait = 0;
            air = 0;
            if (rest <= 0) rest = REST / 2;
        }
    }
}

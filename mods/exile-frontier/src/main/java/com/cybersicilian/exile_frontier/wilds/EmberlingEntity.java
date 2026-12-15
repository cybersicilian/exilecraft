package com.cybersicilian.exile_frontier.wilds;

import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.EventHooks;

/**
 * The Emberling (docs/plans/mob-rosters.md, wave 4; {@code Pyrosaura scintilla}, swarm, Acts 5-6): a salamander the
 * length of a hand, lit from inside, that comes in fives. Its verb is <b>kindle</b>: where it dies, fire starts
 * ({@link #kindle}), if the block under it can burn or takes fire ({@link CinderFauna#EMBERLING_KINDLING}:
 * netherrack, magma, soul sand). It flares each time it is hurt, as a warning. The answers: kill it over stone or
 * any ground that does not burn; or put it out first. Water douses it (its pose): standing in water, a splash bottle
 * of water, a snowball, or a blow that knocks it into a pool. A doused Emberling is dark, bites no one and dies
 * without a spark.
 */
public class EmberlingEntity extends RingBeast {
    public EmberlingEntity(EntityType<? extends EmberlingEntity> type, Level level) {
        super(type, level, "cinder_salamander", "flare", "pop");
    }

    public static AttributeSupplier.Builder emberling() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 8.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, 2.0)
                .add(Attributes.FOLLOW_RANGE, 20.0);
    }

    /** Whether it has been put out (its pose): the renderer draws it dark. */
    public boolean doused() {
        return posed();
    }

    @Override
    protected BossParts.Spec partSpec() {
        return CinderParts.EMBERLING;
    }

    /** A doused Emberling still walks; it only stops biting. */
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
        goalSelector.addGoal(3, new Nip(this));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    /** Puts it out: it goes dark and harmless, and will die without kindling. */
    void douse() {
        if (posed()) return;
        setPosed(true);
        setTarget(null);
        playSound(SoundEvents.FIRE_EXTINGUISH, 0.7F, 1.6F);
        puff(ParticleTypes.CLOUD, position().add(0.0, 0.2, 0.0), 6, 0.2);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!level().isClientSide && !posed() && isInWaterRainOrBubble()) douse();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide) return super.hurt(source, amount);
        if (CinderFauna.cooled(source)) douse();
        boolean hit = super.hurt(source, amount);
        if (hit && isAlive() && !posed()) tell();
        return hit;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (!level().isClientSide && !posed()) kindle();
    }

    /**
     * <b>Kindle.</b> Fire starts in the block it died in, when that block is air and the one under it can burn or is
     * kindling ground. Nothing is replaced or broken, and nothing is lit where mob griefing is off. True when fire
     * was set.
     */
    boolean kindle() {
        Level level = level();
        BlockPos at = blockPosition(), below = at.below();
        act();
        puff(ParticleTypes.LAVA, position(), 4, 0.2);
        BlockState under = level.getBlockState(below);
        if (!EventHooks.canEntityGrief(level, this) || !level.getBlockState(at).isAir()
                || !(under.is(CinderFauna.EMBERLING_KINDLING) || under.isFlammable(level, below, Direction.UP))) {
            return false;
        }
        level.setBlockAndUpdate(at, BaseFireBlock.getState(level, at));
        playSound(SoundEvents.FIRECHARGE_USE, 0.8F, 1.4F);
        return true;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return posed() ? null : SoundEvents.FIRE_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.MAGMA_CUBE_HURT_SMALL;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.MAGMA_CUBE_DEATH_SMALL;
    }

    /** Its bite, which a doused Emberling has lost. */
    static final class Nip extends MeleeAttackGoal {
        private final EmberlingEntity ember;

        Nip(EmberlingEntity ember) {
            super(ember, 1.2, true);
            this.ember = ember;
        }

        @Override
        public boolean canUse() {
            return !ember.posed() && super.canUse();
        }

        @Override
        public boolean canContinueToUse() {
            return !ember.posed() && super.canContinueToUse();
        }
    }
}

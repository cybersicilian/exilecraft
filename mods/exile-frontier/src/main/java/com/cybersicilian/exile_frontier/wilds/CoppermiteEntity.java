package com.cybersicilian.exile_frontier.wilds;

import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.animal.Ocelot;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;
import org.jetbrains.annotations.Nullable;

/**
 * The Coppermite (docs/plans/mob-rosters.md, wave 3; {@code Cuprophaga filaria}, swarm, Acts 3-5): a wire louse the
 * colour of a new coin. Its verb is <b>gnaw</b> ({@link Gnaw}): it goes for live wiring, never for you, chews it
 * loose and dies of the short. One mite, one wire, and the wire lies there as an item to be laid again.
 * <p>What it will chew ({@link #live}): a block in {@link CanopyFauna#COPPERMITE_GNAWS} (redstone dust and the
 * pack's wire tiles) that carries power (a block with no power state always counts), has an open side to stand
 * at, and sits in block light under {@link #LIGHT}.
 * <p>Answers: run the wire behind or inside blocks; light the run; keep a cat (it will not come within
 * {@link #CAT} blocks of one); or step on them, one blow each.
 */
public class CoppermiteEntity extends RingBeast {
    static final int SEEK = 8, LIGHT = 8;
    static final float CAT = 8.0F;
    private Gnaw verb;

    public CoppermiteEntity(EntityType<? extends CoppermiteEntity> type, Level level) {
        super(type, level, "coppermite", "sniff", "gnaw");
    }

    public static AttributeSupplier.Builder coppermite() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 1.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, 0.0)
                .add(Attributes.FOLLOW_RANGE, 12.0);
    }

    Gnaw verb() {
        return verb;
    }

    @Override
    protected BossParts.Spec partSpec() {
        return CanopyParts.COPPERMITE;
    }

    @Override
    protected void registerGoals() {
        verb = new Gnaw(this);
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new PanicGoal(this, 1.5));
        goalSelector.addGoal(1, new AvoidEntityGoal<>(this, Cat.class, CAT, 1.2, 1.5));
        goalSelector.addGoal(1, new AvoidEntityGoal<>(this, Ocelot.class, CAT, 1.2, 1.5));
        goalSelector.addGoal(2, verb);
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
    }

    /** Whether the block at {@code at} is wiring it will chew: tagged, powered, open on a side, and in the dark. */
    public boolean live(BlockPos at) {
        Level level = level();
        BlockState state = level.getBlockState(at);
        if (!state.is(CanopyFauna.COPPERMITE_GNAWS) || level.getBrightness(LightLayer.BLOCK, at) >= LIGHT) return false;
        if (state.hasProperty(BlockStateProperties.POWER) && state.getValue(BlockStateProperties.POWER) == 0) return false;
        if (state.hasProperty(BlockStateProperties.POWERED) && !state.getValue(BlockStateProperties.POWERED)) return false;
        for (Direction side : Direction.values()) {
            BlockPos by = at.relative(side);
            if (level.getBlockState(by).getCollisionShape(level, by).isEmpty()) return true;
        }
        return false;
    }

    /** The nearest live wire within {@link #SEEK} blocks, or null. */
    @Nullable BlockPos wire() {
        return BlockPos.findClosestMatch(blockPosition(), SEEK, 3, this::live).orElse(null);
    }

    /**
     * The short: sparks, the wire at {@code at} pops loose as its own drops (only where mobs may grief; it is never
     * deleted), and the mite is dead of it either way.
     */
    void shortOut(BlockPos at) {
        puff(ParticleTypes.ELECTRIC_SPARK, Vec3.atCenterOf(at), 12, 0.3);
        playSound(SoundEvents.REDSTONE_TORCH_BURNOUT, 1.0F, 1.4F);
        if (live(at) && EventHooks.canEntityGrief(level(), this)) level().destroyBlock(at, true, this);
        kill();
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.SILVERFISH_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.SILVERFISH_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.SILVERFISH_DEATH;
    }

    /**
     * <b>Gnaw.</b> Every {@link #LOOK} ticks it looks for a {@link CoppermiteEntity#live live} wire and walks to it.
     * Within {@link #REACH} blocks of it the mite stops, twitches its feelers and chews for {@link #CHEW} ticks, a
     * scrape and a spray of the wire's own dust every {@link #BEAT} ticks; then it {@link CoppermiteEntity#shortOut
     * shorts} it. A wire that goes dead, is lit or is covered in that time is left, and one it cannot reach in
     * {@link #PATIENCE} ticks is given up.
     */
    static final class Gnaw extends Goal {
        static final int LOOK = 40, CHEW = 60, BEAT = 10, PATIENCE = 300;
        static final double REACH = 1.5;
        private final CoppermiteEntity mite;
        private @Nullable BlockPos wire;
        private int look, chew, patience;

        Gnaw(CoppermiteEntity mite) {
            this.mite = mite;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (look > 0) {
                look -= 2; // canUse runs every other tick
                return false;
            }
            look = LOOK;
            wire = mite.wire();
            return wire != null;
        }

        @Override
        public boolean canContinueToUse() {
            return wire != null && patience > 0 && mite.isAlive() && mite.live(wire);
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            patience = PATIENCE;
            chew = 0;
        }

        @Override
        public void tick() {
            if (wire == null) return;
            Vec3 at = Vec3.atCenterOf(wire);
            if (mite.distanceToSqr(at) > REACH * REACH) {
                patience--;
                chew = 0;
                if (mite.getNavigation().isDone()) mite.getNavigation().moveTo(at.x, wire.getY(), at.z, 1.0);
                return;
            }
            mite.getNavigation().stop();
            mite.face(at);
            if (chew == 0) mite.tell();
            if (chew % BEAT == 0) {
                mite.playSound(SoundEvents.COPPER_HIT, 0.6F, 1.8F);
                mite.puff(new BlockParticleOption(ParticleTypes.BLOCK, mite.level().getBlockState(wire)), at, 4, 0.2);
            }
            if (++chew >= CHEW) {
                mite.act();
                mite.shortOut(wire);
                wire = null;
            }
        }

        @Override
        public void stop() {
            wire = null;
            mite.getNavigation().stop();
        }
    }
}

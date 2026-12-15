package com.cybersicilian.exile_frontier.wilds;

import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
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
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;

/**
 * The Rimeling (docs/plans/mob-rosters.md, Act 3; {@code Pruinula minor}, swarm, Acts 3-4): a knee-high frost
 * spirit with a crown of icicles, met in fours. Its verb is <b>glaze</b>: it shivers, and the water under and around
 * its target sets to frosted ice ({@link Glaze}), Frost Walker's own ice, slick underfoot and gone in a few seconds,
 * so a boat stops dead, a shoreline turns to a slide and the pack walks out over the sea to you. The answers are a
 * torch or a fire (frosted ice melts in block light of {@link RimekinFauna#MELT_LIGHT}, and it will not glaze lit
 * water) and ground that cannot freeze: it glazes water, never stone, earth or planks.
 */
public class RimelingEntity extends RingBeast {
    private Glaze verb;

    public RimelingEntity(EntityType<? extends RimelingEntity> type, Level level) {
        super(type, level, "rimekin", "shiver", "glaze");
    }

    public static AttributeSupplier.Builder rimeling() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 8.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, 2.0)
                .add(Attributes.FOLLOW_RANGE, 20.0);
    }

    Glaze verb() {
        return verb;
    }

    @Override
    protected BossParts.Spec partSpec() {
        return RimekinParts.RIMELING;
    }

    @Override
    protected void registerGoals() {
        verb = new Glaze(this);
        goalSelector.addGoal(1, new FloatGoal(this));
        goalSelector.addGoal(2, verb);
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.2, true));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.AMETHYST_BLOCK_CHIME;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.GLASS_HIT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.GLASS_BREAK;
    }

    @Override
    public float getVoicePitch() {
        return 1.6F;
    }

    /**
     * <b>Glaze.</b> With its target within {@link #SIGHT} blocks and still water in a disc of {@link #DISC} blocks
     * under them, it shivers for {@link #TELL} ticks, then each of those water blocks with air over it, unlit, sets
     * to frosted ice that starts to melt in {@link #MELT_MIN} to {@link #MELT_MAX} ticks (Frost Walker's rule and
     * its numbers). It adds no ice on land, changes nothing where mob griefing is off, and rests {@link #REST} ticks.
     */
    static final class Glaze extends Goal {
        static final int TELL = 15, REST = 100, DISC = 2, MELT_MIN = 60, MELT_MAX = 120;
        static final double SIGHT = 8.0;
        private final RimelingEntity ling;
        private final List<BlockPos> spots = new ArrayList<>();
        private int wait, rest;

        Glaze(RimelingEntity ling) {
            this.ling = ling;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        /** Whether {@code at} is still water open to the air and out of the light: what Frost Walker would freeze. */
        static boolean freezes(Level level, BlockPos at) {
            BlockState state = level.getBlockState(at);
            return state.is(Blocks.WATER) && state.getValue(LiquidBlock.LEVEL) == 0 && level.getBlockState(at.above()).isAir()
                    && !RimekinFauna.warm(level, at.above());
        }

        /** Marks the water under and around {@code target}. True when there is any. */
        boolean mark(LivingEntity target) {
            spots.clear();
            Level level = ling.level();
            BlockPos under = BlockPos.containing(target.getX(), target.getY() - 0.2, target.getZ());
            for (BlockPos at : BlockPos.betweenClosed(under.offset(-DISC, 0, -DISC), under.offset(DISC, 0, DISC))) {
                if (at.distSqr(under) <= DISC * DISC + 1 && freezes(level, at)) spots.add(at.immutable());
            }
            return !spots.isEmpty();
        }

        @Override
        public boolean canUse() {
            if (rest > 0) {
                rest -= 2; // canUse runs every other tick
                return false;
            }
            LivingEntity target = ling.getTarget();
            return target != null && target.isAlive() && ling.distanceTo(target) <= SIGHT
                    && EventHooks.canEntityGrief(ling.level(), ling) && mark(target);
        }

        @Override
        public boolean canContinueToUse() {
            return wait > 0 && ling.isAlive();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            wait = TELL;
            ling.getNavigation().stop();
            ling.tell();
            ling.playSound(SoundEvents.POWDER_SNOW_STEP, 1.0F, 1.6F);
        }

        @Override
        public void tick() {
            ling.getNavigation().stop();
            if (--wait <= 0) glaze();
        }

        /** The marked water sets. Returns how many blocks froze. */
        int glaze() {
            Level level = ling.level();
            int frozen = 0;
            ling.act();
            for (BlockPos at : spots) {
                if (!freezes(level, at)) continue;
                level.setBlockAndUpdate(at, Blocks.FROSTED_ICE.defaultBlockState());
                level.scheduleTick(at, Blocks.FROSTED_ICE, MELT_MIN + ling.getRandom().nextInt(MELT_MAX - MELT_MIN + 1));
                ling.puff(ParticleTypes.SNOWFLAKE, Vec3.atCenterOf(at).add(0.0, 0.6, 0.0), 4, 0.3);
                frozen++;
            }
            if (frozen > 0) ling.playSound(SoundEvents.GLASS_PLACE, 1.0F, 1.4F);
            rest = REST;
            return frozen;
        }

        @Override
        public void stop() {
            wait = 0;
            spots.clear();
            if (rest <= 0) rest = REST / 2;
        }
    }
}

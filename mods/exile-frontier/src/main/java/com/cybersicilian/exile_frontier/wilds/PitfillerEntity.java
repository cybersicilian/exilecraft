package com.cybersicilian.exile_frontier.wilds;

import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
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
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;
import org.jetbrains.annotations.Nullable;

/**
 * The Pitfiller (docs/plans/mob-rosters.md, wave 2; {@code Malleolus obstruens}, bruiser, Acts 1-3): the Knocker
 * grown old and heavy. Its verb is <b>seal</b>: it raps once, long, and gravel comes down from the natural stone
 * roof <em>behind</em> its target, three columns across the way out ({@link Seal}). Then it walks in. The answers are
 * a shovel, a second way out, a roof you built, or its hands ({@link RingParts#HANDS}) broken.
 */
public class PitfillerEntity extends RingBeast {
    private Seal verb;

    public PitfillerEntity(EntityType<? extends PitfillerEntity> type, Level level) {
        super(type, level, "knocker", "knock", "drop");
    }

    public static AttributeSupplier.Builder pitfiller() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 60.0)
                .add(Attributes.MOVEMENT_SPEED, 0.21)
                .add(Attributes.ATTACK_DAMAGE, 6.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.5)
                .add(Attributes.FOLLOW_RANGE, 24.0);
    }

    Seal verb() {
        return verb;
    }

    @Override
    protected BossParts.Spec partSpec() {
        return RingParts.PITFILLER;
    }

    @Override
    protected void registerGoals() {
        verb = new Seal(this);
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
        return SoundEvents.GRAVEL_HIT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.STONE_BREAK;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.DEEPSLATE_BREAK;
    }

    @Override
    public float getVoicePitch() {
        return 0.6F;
    }

    /**
     * <b>Seal.</b> With its target in sight within {@link #SIGHT} blocks and natural stone for a roof behind the
     * target, it raps for {@link #TELL} ticks while grit falls along the line that will close, then gravel drops
     * there, two deep in three columns. It never digs the roof away (the gravel is new), cannot bring down a roof
     * the player built, and drops nothing where mob griefing is off. Then it rests {@link #REST} ticks.
     */
    static final class Seal extends Goal {
        static final int TELL = 30, REST = 240, ROOF = 6;
        static final double SIGHT = 14.0, BEHIND = 3.0;
        private final PitfillerEntity filler;
        private final BlockPos[] line = new BlockPos[3];
        private int wait, rest;

        Seal(PitfillerEntity filler) {
            this.filler = filler;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        /** The air block under the natural stone roof over {@code feet}, or null. */
        static @Nullable BlockPos roofAt(Level level, BlockPos feet) {
            BlockPos.MutableBlockPos at = feet.mutable();
            if (!level.getBlockState(at).isAir()) return null;
            for (int up = 1; up <= ROOF; up++) {
                at.move(0, 1, 0);
                BlockState state = level.getBlockState(at);
                if (state.isAir()) continue;
                return up > 2 && state.is(BlockTags.BASE_STONE_OVERWORLD) ? at.below().immutable() : null;
            }
            return null;
        }

        /** Marks the three columns behind {@code target} as seen from the Pitfiller. True when the middle one has a roof to give. */
        boolean mark(LivingEntity target) {
            Vec3 away = target.position().subtract(filler.position()).multiply(1.0, 0.0, 1.0);
            if (away.lengthSqr() < 1.0E-4) return false;
            away = away.normalize();
            Vec3 mid = target.position().add(away.scale(BEHIND));
            Vec3 side = new Vec3(-away.z, 0.0, away.x);
            for (int i = 0; i < 3; i++) {
                Vec3 at = mid.add(side.scale(i - 1));
                line[i] = roofAt(filler.level(), BlockPos.containing(at.x, target.getY() + 0.5, at.z));
            }
            return line[1] != null;
        }

        @Override
        public boolean canUse() {
            if (rest > 0) {
                rest -= 2; // canUse runs every other tick
                return false;
            }
            LivingEntity target = filler.getTarget();
            if (target == null || !target.isAlive() || filler.broken(RingParts.HANDS)) return false;
            return filler.distanceTo(target) <= SIGHT && filler.hasLineOfSight(target) && mark(target);
        }

        @Override
        public boolean canContinueToUse() {
            return wait > 0 && filler.isAlive() && !filler.broken(RingParts.HANDS);
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            wait = TELL;
            filler.getNavigation().stop();
            filler.tell();
            filler.playSound(SoundEvents.STONE_HIT, 2.0F, 0.4F);
        }

        @Override
        public void tick() {
            filler.getNavigation().stop();
            if (wait % 6 == 0) {
                for (BlockPos at : line) {
                    if (at != null) filler.puff(new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.GRAVEL.defaultBlockState()),
                            Vec3.atCenterOf(at), 8, 0.3);
                }
            }
            if (--wait <= 0) drop();
        }

        /** The roof lets go along the line. */
        void drop() {
            Level level = filler.level();
            filler.act();
            if (EventHooks.canEntityGrief(level, filler)) {
                for (BlockPos at : line) {
                    if (at == null) continue;
                    for (BlockPos fall : new BlockPos[] {at, at.below()}) {
                        if (level.getBlockState(fall).isAir()) {
                            FallingBlockEntity.fall(level, fall, Blocks.GRAVEL.defaultBlockState()).setHurtsEntities(1.0F, 6);
                        }
                    }
                    level.playSound(null, at, SoundEvents.GRAVEL_BREAK, SoundSource.HOSTILE, 1.2F, 0.7F);
                }
            }
            rest = REST;
        }

        @Override
        public void stop() {
            wait = 0;
            if (rest <= 0) rest = REST / 2;
        }
    }
}

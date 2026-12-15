package com.cybersicilian.exile_frontier.wilds;

import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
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
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;
import org.jetbrains.annotations.Nullable;

/**
 * The Mouldmaker (docs/plans/mob-rosters.md, Act 4; {@code Fusilis formator}, bruiser, Acts 4-6): a broad casting
 * that carries the mould it came out of. Its verb is <b>recast</b> ({@link Recast}): it leaves the fight, walks to
 * where a Cast Husk fell, bends over the place for a long while, and a new Husk stands up there. The answers: kill
 * it first, or break its {@link CastingsParts#MOULD}. A Husk that fell more than
 * {@link CastingsFauna#FALLEN_LIFE} ticks ago is past recasting.
 */
public class MouldmakerEntity extends RingBeast implements CastingsFauna.Cast {
    private Recast verb;

    public MouldmakerEntity(EntityType<? extends MouldmakerEntity> type, Level level) {
        super(type, level, "mouldmaker", "pack", "stand");
    }

    public static AttributeSupplier.Builder mouldmaker() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 70.0)
                .add(Attributes.MOVEMENT_SPEED, 0.2)
                .add(Attributes.ATTACK_DAMAGE, 7.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.6)
                .add(Attributes.FOLLOW_RANGE, 24.0);
    }

    Recast verb() {
        return verb;
    }

    @Override
    protected BossParts.Spec partSpec() {
        return CastingsParts.MOULDMAKER;
    }

    @Override
    protected void registerGoals() {
        verb = new Recast(this);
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
        return SoundEvents.IRON_GOLEM_STEP;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.IRON_GOLEM_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.IRON_GOLEM_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return 0.7F;
    }

    /**
     * <b>Recast.</b> When a Husk has fallen within {@link #RANGE} blocks it walks there (giving the place up after
     * {@link #WALK} ticks of trying), bends over it for {@link #TELL} ticks while flame licks the floor, and a Cast
     * Husk stands up, set on whoever the Mouldmaker was fighting. Then it rests {@link #REST} ticks.
     */
    static final class Recast extends Goal {
        static final int TELL = 80, REST = 200, WALK = 300;
        static final double RANGE = 24.0, REACH = 2.5;
        private final MouldmakerEntity maker;
        private @Nullable BlockPos spot;
        private int wait, walked, rest;

        Recast(MouldmakerEntity maker) {
            this.maker = maker;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (rest > 0) {
                rest -= 2; // canUse runs every other tick
                return false;
            }
            if (maker.broken(CastingsParts.MOULD)) return false;
            spot = CastingsFauna.nearestFallen(maker.level(), maker.position(), RANGE);
            return spot != null;
        }

        @Override
        public boolean canContinueToUse() {
            return spot != null && maker.isAlive() && !maker.broken(CastingsParts.MOULD);
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            wait = 0;
            walked = 0;
        }

        @Override
        public void tick() {
            if (spot == null) return;
            Vec3 at = Vec3.atBottomCenterOf(spot);
            if (wait == 0) { // still walking there
                if (!spot.closerToCenterThan(maker.position(), REACH)) {
                    if (maker.getNavigation().isDone()) maker.getNavigation().moveTo(at.x, at.y, at.z, 1.0);
                    if (++walked > WALK) {
                        CastingsFauna.stood(maker.level(), spot);
                        spot = null;
                    }
                    return;
                }
                wait = TELL;
                maker.tell();
                maker.playSound(SoundEvents.ANVIL_USE, 1.0F, 0.6F);
            }
            maker.getNavigation().stop();
            maker.face(at);
            if (wait % 10 == 0) maker.puff(ParticleTypes.FLAME, at.add(0.0, 0.2, 0.0), 6, 0.3);
            if (--wait <= 0) stand();
        }

        /** The new Husk stands up where the old one fell. */
        void stand() {
            BlockPos at = spot;
            spot = null;
            rest = REST;
            if (at == null || !(maker.level() instanceof ServerLevel level)) return;
            CastingsFauna.stood(level, at);
            maker.act();
            CastHuskEntity husk = CastingsFauna.CAST_HUSK.get().create(level);
            if (husk == null) return;
            husk.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, maker.getYRot(), 0.0F);
            EventHooks.finalizeMobSpawn(husk, level, level.getCurrentDifficultyAt(at), MobSpawnType.MOB_SUMMONED, null);
            husk.markRecast();
            level.addFreshEntity(husk);
            husk.setTarget(maker.getTarget());
            level.playSound(null, at, SoundEvents.ANVIL_PLACE, maker.getSoundSource(), 1.0F, 0.8F);
            maker.puff(ParticleTypes.LARGE_SMOKE, Vec3.atCenterOf(at), 12, 0.4);
        }

        @Override
        public void stop() {
            wait = 0;
            spot = null;
            if (rest <= 0) rest = REST / 4;
        }
    }
}

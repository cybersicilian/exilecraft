package com.cybersicilian.exile_frontier.wilds;

import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The Dronehorn (docs/plans/mob-rosters.md, wave 2; {@code Bombicervus dissonus}, bruiser, Acts 2-4): a stag of the
 * Dissonance whose plate antlers ring. Its verb is <b>resonate</b>: it lowers its head and hums, louder and higher
 * for {@link Resonate#TELL} ticks, and then every shard ({@link RingFauna#DRONEHORN_SHARDS}) within
 * {@link Resonate#RING} blocks of it bursts at whatever stands by it. The shards are the danger, not the stag: fight
 * it on bare ground, or break its antlers ({@link RingParts#ANTLERS}) and it cannot hum at all.
 */
public class DronehornEntity extends RingBeast {
    private Resonate verb;

    public DronehornEntity(EntityType<? extends DronehornEntity> type, Level level) {
        super(type, level, "dronehorn", "hum", "ring");
    }

    public static AttributeSupplier.Builder dronehorn() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 70.0)
                .add(Attributes.MOVEMENT_SPEED, 0.26)
                .add(Attributes.ATTACK_DAMAGE, 6.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.4)
                .add(Attributes.FOLLOW_RANGE, 24.0);
    }

    Resonate verb() {
        return verb;
    }

    @Override
    protected BossParts.Spec partSpec() {
        return RingParts.DRONEHORN;
    }

    @Override
    protected void registerGoals() {
        verb = new Resonate(this);
        goalSelector.addGoal(1, new FloatGoal(this));
        goalSelector.addGoal(2, verb);
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.1, true));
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
        return SoundEvents.AMETHYST_BLOCK_HIT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.AMETHYST_CLUSTER_BREAK;
    }

    /**
     * <b>Resonate.</b> With its target within {@link #SIGHT} blocks it stands and hums for {@link #TELL} ticks, a
     * note every {@link #BEAT} ticks that climbs, and the shards in reach shed sparks. Then they burst: each shard
     * within {@link #RING} blocks hurts everything within {@link #BURST} blocks of itself but the Dronehorn. The
     * shard blocks are left standing. With no shard in reach the ring is only a noise. It rests {@link #REST} ticks.
     */
    static final class Resonate extends Goal {
        static final int TELL = 60, BEAT = 10, REST = 200, RING = 6;
        static final double SIGHT = 10.0, BURST = 2.5;
        private final DronehornEntity horn;
        private int wait, rest;

        Resonate(DronehornEntity horn) {
            this.horn = horn;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (rest > 0) {
                rest -= 2; // canUse runs every other tick
                return false;
            }
            LivingEntity target = horn.getTarget();
            return target != null && target.isAlive() && !horn.broken(RingParts.ANTLERS) && horn.distanceTo(target) <= SIGHT;
        }

        @Override
        public boolean canContinueToUse() {
            return wait > 0 && horn.isAlive() && !horn.broken(RingParts.ANTLERS);
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            wait = TELL;
            horn.getNavigation().stop();
            horn.tell();
        }

        @Override
        public void tick() {
            horn.getNavigation().stop();
            if (wait % BEAT == 0) {
                float pitch = 0.5F + 1.2F * (TELL - wait) / TELL;
                horn.playSound(SoundEvents.NOTE_BLOCK_DIDGERIDOO.value(), 2.0F, pitch);
                horn.puff(ParticleTypes.NOTE, horn.position().add(0.0, horn.getBbHeight() + 0.5, 0.0), 1, 0.3);
                shards(false);
            }
            if (--wait <= 0) {
                horn.act();
                horn.playSound(SoundEvents.AMETHYST_BLOCK_RESONATE, 3.0F, 1.6F);
                shards(true);
                rest = REST;
            }
        }

        /** Every shard in reach sparks, or with {@code burst} goes off. Returns how many. */
        int shards(boolean burst) {
            Level level = horn.level();
            BlockPos centre = horn.blockPosition();
            int found = 0;
            for (BlockPos at : BlockPos.betweenClosed(centre.offset(-RING, -3, -RING), centre.offset(RING, 3, RING))) {
                BlockState state = level.getBlockState(at);
                if (!state.is(RingFauna.DRONEHORN_SHARDS)) continue;
                found++;
                Vec3 mid = Vec3.atCenterOf(at);
                horn.puff(new BlockParticleOption(ParticleTypes.BLOCK, state), mid, burst ? 20 : 3, 0.4);
                if (!burst) continue;
                level.playSound(null, at, SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 1.0F, 1.4F);
                for (LivingEntity near : level.getEntitiesOfClass(LivingEntity.class, new AABB(mid, mid).inflate(BURST),
                        e -> e != horn && e.isAlive() && !(e instanceof DronehornEntity))) {
                    horn.strike(near, 1.0F);
                }
            }
            return found;
        }

        @Override
        public void stop() {
            wait = 0;
            if (rest <= 0) rest = REST / 2;
        }
    }
}

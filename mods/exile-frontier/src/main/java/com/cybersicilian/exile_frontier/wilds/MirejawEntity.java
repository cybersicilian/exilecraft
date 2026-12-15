package com.cybersicilian.exile_frontier.wilds;

import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForgeMod;
import org.jetbrains.annotations.Nullable;

/**
 * The mirejaws (docs/plans/mob-rosters.md, wave 2; genus {@code Limivorax}): squat mire toads, all mouth, one shape
 * at three sizes.
 * <ul>
 *   <li><b>Tadshoal</b> ({@code L. minimus}, swarm, Acts 0-2): <b>shoal</b>. It bites only what stands in water
 *   ({@link ShoalBite}); on a plank walk or a bank you are nothing to it.</li>
 *   <li><b>Gulpjaw</b> ({@code L. lingua}, common, Acts 1-2): <b>tongue</b>. It gapes, then its tongue yanks you to
 *   it ({@link Tongue}); a raised shield takes the pull, and the tongue ({@link RingParts#TONGUE}) breaks.</li>
 *   <li><b>Sump Matron</b> ({@code L. matrona}, bruiser, Acts 2-3): <b>swallow</b>. She gulps the nearest creature
 *   whole and holds it ({@link Swallow}); blows on her let it out, the belly ({@link RingParts#BELLY}) soonest. An
 *   animal fed to her first keeps her full (her pose).</li>
 * </ul>
 * All three breathe water and walk the pond floor.
 */
public class MirejawEntity extends RingBeast {
    private @Nullable Goal verb;
    /** Damage taken since the Matron last swallowed: enough of it and she spits. */
    private float retched;

    public MirejawEntity(EntityType<? extends MirejawEntity> type, Level level) {
        super(type, level, "mirejaw", type == RingFauna.TADSHOAL.get() ? "snap" : "gape",
                type == RingFauna.TADSHOAL.get() ? "snap" : type == RingFauna.GULPJAW.get() ? "lash" : "gulp");
        setPathfindingMalus(PathType.WATER, 0.0F);
    }

    public static AttributeSupplier.Builder tadshoal() {
        return attributes(5.0, 0.3, 1.5);
    }

    public static AttributeSupplier.Builder gulpjaw() {
        return attributes(24.0, 0.22, 3.0);
    }

    public static AttributeSupplier.Builder sumpMatron() {
        return attributes(70.0, 0.18, 5.0).add(Attributes.KNOCKBACK_RESISTANCE, 0.7);
    }

    private static AttributeSupplier.Builder attributes(double health, double speed, double attack) {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, health)
                .add(Attributes.MOVEMENT_SPEED, speed)
                .add(Attributes.ATTACK_DAMAGE, attack)
                .add(Attributes.FOLLOW_RANGE, 20.0)
                .add(NeoForgeMod.SWIM_SPEED, 1.8);
    }

    @Nullable Goal verb() {
        return verb;
    }

    /** A full Matron holds no one. */
    @Override
    boolean stillWhilePosed() {
        return false;
    }

    @Override
    protected BossParts.Spec partSpec() {
        EntityType<?> type = getType();
        return type == RingFauna.TADSHOAL.get() ? RingParts.TADSHOAL : type == RingFauna.GULPJAW.get() ? RingParts.GULPJAW
                : RingParts.SUMP_MATRON;
    }

    @Override
    protected void registerGoals() {
        EntityType<?> type = getType();
        if (type == RingFauna.TADSHOAL.get()) {
            goalSelector.addGoal(2, new ShoalBite(this));
        } else if (type == RingFauna.GULPJAW.get()) {
            verb = new Tongue(this);
            goalSelector.addGoal(2, verb);
            goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.0, true));
        } else {
            verb = new Swallow(this);
            goalSelector.addGoal(2, verb);
            goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.0, true));
        }
        goalSelector.addGoal(5, new RandomStrollGoal(this, 0.8));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hit = super.hurt(source, amount);
        if (hit) retched += amount;
        return hit;
    }

    // Breathing under water comes from minecraft:can_breathe_under_water (LivingEntity.canBreatheUnderwater is final).

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.FROG_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.FROG_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.FROG_DEATH;
    }

    @Override
    public float getVoicePitch() {
        EntityType<?> type = getType();
        return type == RingFauna.TADSHOAL.get() ? 1.8F : type == RingFauna.GULPJAW.get() ? 0.9F : 0.5F;
    }

    /** <b>Shoal.</b> The Tadshoal's bite: only at a target that stands in water, and it lets go the moment they leave it. */
    static final class ShoalBite extends MeleeAttackGoal {
        private final MirejawEntity fry;

        ShoalBite(MirejawEntity fry) {
            super(fry, 1.2, true);
            this.fry = fry;
        }

        private boolean wet() {
            LivingEntity target = fry.getTarget();
            return target != null && target.isInWater();
        }

        @Override
        public boolean canUse() {
            return wet() && super.canUse();
        }

        @Override
        public boolean canContinueToUse() {
            return wet() && super.canContinueToUse();
        }
    }

    /**
     * <b>Tongue.</b> With its target between {@link #NEAR} and {@link #FAR} blocks off and in sight, the Gulpjaw
     * gapes for {@link #TELL} ticks, then its tongue goes out: the target is yanked to it, unless they hold a shield
     * up, which takes the pull. Then it rests {@link #REST} ticks. A broken tongue pulls nothing.
     */
    static final class Tongue extends Goal {
        static final int TELL = 15, REST = 100;
        static final double NEAR = 3.0, FAR = 8.0, PULL = 1.3;
        private final MirejawEntity jaw;
        private int wait, rest;

        Tongue(MirejawEntity jaw) {
            this.jaw = jaw;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (rest > 0) {
                rest -= 2; // canUse runs every other tick
                return false;
            }
            LivingEntity target = jaw.getTarget();
            if (target == null || !target.isAlive() || jaw.broken(RingParts.TONGUE)) return false;
            double d = jaw.distanceTo(target);
            return d >= NEAR && d <= FAR && jaw.hasLineOfSight(target);
        }

        @Override
        public boolean canContinueToUse() {
            return wait > 0 && jaw.getTarget() != null && !jaw.broken(RingParts.TONGUE);
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            wait = TELL;
            jaw.getNavigation().stop();
            jaw.tell();
            jaw.playSound(SoundEvents.FROG_AMBIENT, 1.5F, 0.5F);
        }

        @Override
        public void tick() {
            LivingEntity target = jaw.getTarget();
            if (target == null) return;
            jaw.face(target.position());
            if (--wait > 0) return;
            lash(target);
        }

        /** The tongue goes out at {@code target}. True when it pulled them. */
        boolean lash(LivingEntity target) {
            rest = REST;
            jaw.act();
            jaw.playSound(SoundEvents.FROG_TONGUE, 1.5F, 0.7F);
            if (target.isBlocking() || jaw.distanceTo(target) > FAR + 1.0 || !jaw.hasLineOfSight(target)) {
                if (target.isBlocking()) target.playSound(SoundEvents.SHIELD_BLOCK, 1.0F, 1.0F);
                return false;
            }
            Vec3 pull = jaw.position().subtract(target.position()).normalize().scale(PULL);
            target.setDeltaMovement(pull.x, 0.35, pull.z);
            target.hurtMarked = true;
            return true;
        }
    }

    /**
     * <b>Swallow.</b> The Matron takes the nearest living thing within {@link #REACH} blocks, animal or player: she
     * gapes for {@link #TELL} ticks, and if it is still in reach she gulps it. A swallowed player is held inside her
     * for up to {@link #HOLD} ticks and hurt once a second; {@link #SPIT} damage dealt to her in that time (her belly
     * takes half again) and she spits them out. A swallowed animal is simply eaten, and she is full (her pose) and
     * swallows nothing more for {@link #FULL} ticks: the decoy.
     */
    static final class Swallow extends Goal {
        static final int TELL = 20, HOLD = 100, FULL = 1200;
        static final double REACH = 3.0;
        static final float SPIT = 8.0F;
        private final MirejawEntity matron;
        private @Nullable LivingEntity prey;
        private int wait, hold, full;

        Swallow(MirejawEntity matron) {
            this.matron = matron;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (full > 0) {
                full -= 2; // canUse runs every other tick
                if (full <= 0) matron.setPosed(false);
                return false;
            }
            List<LivingEntity> near = matron.level().getEntitiesOfClass(LivingEntity.class,
                    matron.getBoundingBox().inflate(REACH), e -> e.isAlive() && e != matron
                            && (e instanceof Animal || e instanceof Player p && !p.isCreative() && !p.isSpectator()));
            prey = near.stream().min((a, b) -> Double.compare(a.distanceToSqr(matron), b.distanceToSqr(matron))).orElse(null);
            return prey != null;
        }

        @Override
        public boolean canContinueToUse() {
            return prey != null && prey.isAlive() && matron.isAlive() && (wait > 0 || hold > 0);
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            wait = TELL;
            hold = 0;
            matron.getNavigation().stop();
            matron.tell();
            matron.playSound(SoundEvents.FROG_AMBIENT, 2.0F, 0.3F);
        }

        @Override
        public void tick() {
            if (prey == null) return;
            matron.getNavigation().stop();
            if (wait > 0) {
                matron.face(prey.position());
                if (--wait == 0) gulp();
                return;
            }
            if (hold <= 0) return;
            prey.teleportTo(matron.getX(), matron.getY() + 0.2, matron.getZ());
            prey.setDeltaMovement(Vec3.ZERO);
            prey.hurtMarked = true;
            if (hold % 20 == 0) matron.strike(prey, 0.5F);
            if (--hold <= 0 || matron.retched >= SPIT) spit();
        }

        /** The mouth closes. Out of reach by now, the prey is missed. */
        void gulp() {
            if (prey == null || matron.distanceTo(prey) > REACH + 1.0) {
                prey = null;
                return;
            }
            matron.act();
            matron.playSound(SoundEvents.GENERIC_EAT, 2.0F, 0.5F);
            if (prey instanceof Animal animal) {
                animal.hurt(matron.damageSources().mobAttack(matron), Float.MAX_VALUE);
                matron.setPosed(true);
                full = FULL;
                prey = null;
                return;
            }
            matron.retched = 0.0F;
            hold = HOLD;
        }

        /** Out it comes, thrown ahead of her. */
        void spit() {
            if (prey != null) {
                Vec3 ahead = matron.getLookAngle().multiply(1.0, 0.0, 1.0).normalize().scale(0.9);
                prey.setDeltaMovement(ahead.x, 0.4, ahead.z);
                prey.hurtMarked = true;
                matron.playSound(SoundEvents.PLAYER_BURP, 2.0F, 0.5F);
            }
            hold = 0;
            prey = null;
            full = 200; // she takes a breath before she tries again; not full, so no pose
        }

        @Override
        public void stop() {
            if (hold > 0) spit();
            prey = null;
        }

        /** GameTests: whether she holds someone now. */
        boolean holding() {
            return hold > 0;
        }
    }
}

package com.cybersicilian.exile_frontier.wilds;

import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import java.util.EnumSet;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Scoria Back (docs/plans/mob-rosters.md, wave 4; {@code Fumichelys spirans}, bruiser, Acts 5-7): a heavy
 * salamander under a basalt shell with three chimneys on it. Its verb is <b>vent</b> ({@link Vent}): it turns its
 * shell toward its target, {@link #TURN} degrees a tick and no faster, and vents a cone of heat {@link #LENGTH}
 * blocks long out of its back. The heat stays where it was vented for {@link #LINGER} ticks ({@link #sear}): flame
 * in the air, and whoever stands in it burns. It lays no fire or lava and changes no block.
 * <p>The answers: cool the vents ({@link CinderParts#VENTS}). They break under blows, and at once under water: a
 * splash bottle of water, a snowball, or the Scoria Back standing in water or rain. The break stuns it (its pose)
 * for {@link #STUN} ticks, puts out the heat it had vented, and it never vents again. Or stand on its flank: the
 * cone is narrow and it turns slowly. Anything that keeps fire off (a Fire Resistance potion) walks through.
 */
public class ScoriaBackEntity extends RingBeast {
    static final int STUN = 100, LINGER = 80, SEAR = 10, BURNS = 4;
    static final float TURN = 6.0F;
    static final double LENGTH = 6.0, SPREAD = 0.3, HEIGHT = 2.0;
    private int stun, heat;
    private @Nullable Vec3 heatFrom, heatAlong;

    public ScoriaBackEntity(EntityType<? extends ScoriaBackEntity> type, Level level) {
        super(type, level, "scoria_back", "brace", "vent");
    }

    public static AttributeSupplier.Builder scoriaBack() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 80.0)
                .add(Attributes.MOVEMENT_SPEED, 0.2)
                .add(Attributes.ATTACK_DAMAGE, 7.0)
                .add(Attributes.ARMOR, 6.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.7)
                .add(Attributes.FOLLOW_RANGE, 24.0);
    }

    /** Whether it lies stunned, its vents cooled (its pose). */
    public boolean stunned() {
        return posed();
    }

    /** Ticks of heat left in the cone it last vented; 0 when the air is clear. */
    int heat() {
        return heat;
    }

    @Override
    protected BossParts.Spec partSpec() {
        return CinderParts.SCORIA_BACK;
    }

    @Override
    public boolean isSensitiveToWater() {
        return true;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new FloatGoal(this));
        goalSelector.addGoal(2, new Vent(this));
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.0, true));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    /** Water on the shell breaks the vents outright. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!level().isClientSide && CinderFauna.cooled(source)) parts().shatter(CinderParts.VENTS, false);
        return super.hurt(source, amount);
    }

    /** The vents broke, by a blow or by water: it is stunned and its heat goes out. */
    @Override
    protected void onPartBroken(String zone, Vec3 at, @Nullable DamageSource source) {
        if (!zone.equals(CinderParts.VENTS)) return;
        stun = STUN;
        heat = 0;
        setPosed(true);
        getNavigation().stop();
        playSound(SoundEvents.LAVA_EXTINGUISH, 1.5F, 0.8F);
        puff(ParticleTypes.CLOUD, at, 20, 0.5);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide) return;
        if (!broken(CinderParts.VENTS) && isInWaterRainOrBubble()) parts().shatter(CinderParts.VENTS, false);
        if (posed() && --stun <= 0) setPosed(false);
        if (heat > 0) {
            heat--;
            sear(heat % SEAR == 0);
        }
    }

    /** Turns its back toward {@code at}, {@link #TURN} degrees at most. True when the shell is square on. */
    boolean turnShell(Vec3 at) {
        float want = (float) (Mth.atan2(at.z - getZ(), at.x - getX()) * (180.0 / Math.PI)) + 90.0F;
        float yaw = Mth.approachDegrees(getYRot(), want, TURN);
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
        return Math.abs(Mth.wrapDegrees(want - yaw)) < 1.0F;
    }

    /** Lets the heat go, out of its back as it stands now. */
    void vent() {
        heatFrom = position().add(0.0, 0.5, 0.0);
        heatAlong = Vec3.directionFromRotation(0.0F, getYRot()).scale(-1.0);
        heat = LINGER;
        act();
        playSound(SoundEvents.BLAZE_SHOOT, 2.0F, 0.5F);
    }

    /** Whether {@code at} is in the cone from {@code from} along the flat unit vector {@code along}. */
    static boolean inCone(Vec3 from, Vec3 along, Vec3 at) {
        Vec3 to = at.subtract(from);
        double out = to.x * along.x + to.z * along.z;
        if (out < 0.0 || out > LENGTH || Math.abs(to.y) > HEIGHT) return false;
        return Math.abs(to.x * along.z - to.z * along.x) <= 0.5 + out * SPREAD;
    }

    /** The lingering heat: flame along the cone, and with {@code burn} everything in it that can burn is set alight and hurt. */
    private void sear(boolean burn) {
        Vec3 from = heatFrom, along = heatAlong;
        if (from == null || along == null) return;
        if (heat % 4 == 0) {
            for (int out = 1; out <= LENGTH; out++) {
                puff(out % 2 == 0 ? ParticleTypes.FLAME : ParticleTypes.SMOKE, from.add(along.scale(out)).add(0.0, 0.4, 0.0), 3,
                        0.2 + out * SPREAD * 0.5);
            }
        }
        if (!burn) return;
        float hurt = (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * 0.5F;
        for (LivingEntity caught : level().getEntitiesOfClass(LivingEntity.class,
                new AABB(from, from.add(along.scale(LENGTH))).inflate(LENGTH * SPREAD + 1.0, HEIGHT, LENGTH * SPREAD + 1.0),
                e -> e != this && e.isAlive() && !e.fireImmune() && inCone(from, along, e.position()))) {
            caught.igniteForSeconds(BURNS);
            caught.hurt(damageSources().inFire(), hurt);
        }
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return posed() ? null : SoundEvents.STRIDER_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.BASALT_HIT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.STRIDER_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return 0.6F;
    }

    /**
     * <b>Vent.</b> With its target within {@link #SIGHT} blocks it stops and turns its shell to them for
     * {@link #TELL} ticks, hissing; a target that keeps moving round it stays off the line. Then the heat goes
     * where the shell points, and it rests {@link #REST} ticks and fights with its jaws.
     */
    static final class Vent extends Goal {
        static final int TELL = 40, REST = 200;
        static final double SIGHT = 7.0;
        private final ScoriaBackEntity scoria;
        private int wait, rest;

        Vent(ScoriaBackEntity scoria) {
            this.scoria = scoria;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (rest > 0) {
                rest -= 2; // canUse runs every other tick
                return false;
            }
            LivingEntity target = scoria.getTarget();
            return target != null && target.isAlive() && !scoria.broken(CinderParts.VENTS) && scoria.distanceTo(target) <= SIGHT;
        }

        @Override
        public boolean canContinueToUse() {
            return wait > 0 && scoria.isAlive() && !scoria.broken(CinderParts.VENTS);
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            wait = TELL;
            scoria.getNavigation().stop();
            scoria.tell();
            scoria.playSound(SoundEvents.LAVA_AMBIENT, 2.0F, 0.6F);
        }

        @Override
        public void tick() {
            scoria.getNavigation().stop();
            LivingEntity target = scoria.getTarget();
            if (target != null) scoria.turnShell(target.position());
            if (wait % 10 == 0) scoria.puff(ParticleTypes.LARGE_SMOKE, scoria.position().add(0.0, scoria.getBbHeight(), 0.0), 4, 0.3);
            if (--wait <= 0) {
                scoria.vent();
                rest = REST;
            }
        }

        @Override
        public void stop() {
            wait = 0;
            if (rest <= 0) rest = REST / 2;
        }
    }
}

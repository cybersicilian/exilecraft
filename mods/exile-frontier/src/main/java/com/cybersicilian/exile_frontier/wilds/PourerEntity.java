package com.cybersicilian.exile_frontier.wilds;

import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import java.util.EnumSet;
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
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Pourer (docs/plans/mob-rosters.md, Act 4; {@code Fusilis fundens}, skirmisher, Acts 4-5): a squat casting with
 * a long ladle for an arm. Its verb is <b>pour</b> ({@link Pour}): it lifts the ladle, then tips molten metal onto
 * the floor where its target stood, a puddle three blocks square that burns whoever stands in it
 * ({@link CastingsFauna#pour}) and then sets into one raw ore to take. No block is placed. The answers: water
 * (a bucket, a splash bottle, rain or a wet floor quenches the puddle at once, and it will not pour onto a floor
 * that is already wet), or its {@link CastingsParts#LADLE} broken. Step off the mark and it burns nobody.
 */
public class PourerEntity extends RingBeast implements CastingsFauna.Cast {
    private Pour verb;

    public PourerEntity(EntityType<? extends PourerEntity> type, Level level) {
        super(type, level, "pourer", "raise", "pour");
    }

    public static AttributeSupplier.Builder pourer() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 24.0)
                .add(Attributes.MOVEMENT_SPEED, 0.26)
                .add(Attributes.ATTACK_DAMAGE, 3.0)
                .add(Attributes.FOLLOW_RANGE, 24.0);
    }

    Pour verb() {
        return verb;
    }

    @Override
    protected BossParts.Spec partSpec() {
        return CastingsParts.POURER;
    }

    @Override
    protected void registerGoals() {
        verb = new Pour(this);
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
        return SoundEvents.LAVA_POP;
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
        return 1.6F;
    }

    /**
     * <b>Pour.</b> With its target in sight within {@link #REACH} blocks over a dry floor, it lifts the ladle for
     * {@link #TELL} ticks while sparks fall on the floor it has marked (where the target stood when it began), then
     * tips: a puddle there. Then it rests {@link #REST} ticks.
     */
    static final class Pour extends Goal {
        static final int TELL = 25, REST = 160;
        static final double REACH = 6.0;
        private final PourerEntity pourer;
        private @Nullable BlockPos mark;
        private int wait, rest;

        Pour(PourerEntity pourer) {
            this.pourer = pourer;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (rest > 0) {
                rest -= 2; // canUse runs every other tick
                return false;
            }
            LivingEntity target = pourer.getTarget();
            if (target == null || !target.isAlive() || pourer.broken(CastingsParts.LADLE)) return false;
            if (pourer.distanceTo(target) > REACH || !pourer.hasLineOfSight(target)) return false;
            mark = CastingsFauna.floor(pourer.level(), target.blockPosition());
            return mark != null && !CastingsFauna.wet(pourer.level(), mark);
        }

        @Override
        public boolean canContinueToUse() {
            return wait > 0 && pourer.isAlive() && !pourer.broken(CastingsParts.LADLE);
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            wait = TELL;
            pourer.getNavigation().stop();
            pourer.tell();
            pourer.playSound(SoundEvents.LAVA_AMBIENT, 1.5F, 1.4F);
        }

        @Override
        public void tick() {
            if (mark == null) return;
            pourer.getNavigation().stop();
            pourer.face(Vec3.atBottomCenterOf(mark));
            if (wait % 5 == 0) pourer.puff(ParticleTypes.LAVA, Vec3.atBottomCenterOf(mark), 4, 0.8);
            if (--wait <= 0) {
                pourer.act();
                CastingsFauna.pour(pourer.level(), mark);
                rest = REST;
            }
        }

        @Override
        public void stop() {
            wait = 0;
            mark = null;
            if (rest <= 0) rest = REST / 2;
        }
    }
}

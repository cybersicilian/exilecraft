package com.cybersicilian.exile_frontier.wilds;

import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import java.util.EnumSet;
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

/**
 * The Rime Mother (docs/plans/mob-rosters.md, Act 3's rare spawn; {@code Pruinula mater}, bruiser, Acts 3-5, banded
 * two acts up as a not-yet): the Rimeling grown to twice a man's height, crowned with icicles. Her verb is
 * <b>chill</b>: she draws breath, then blows, and everyone she can see in reach freezes as if they stood in powder
 * snow ({@link Chill}): the frost creeps over the hearts, they slow, and frozen through they take the cold's own
 * damage. Vanilla's rules answer her: one piece of leather armour keeps a body from freezing, and so does standing in
 * firelight (block light of {@link RimekinFauna#MELT_LIGHT}: by a torch, a campfire, a lantern). A wall between you
 * stops the breath, and with her crown ({@link RimekinParts#CROWN}) broken she has none.
 */
public class RimeMotherEntity extends RingBeast {
    private Chill verb;

    public RimeMotherEntity(EntityType<? extends RimeMotherEntity> type, Level level) {
        super(type, level, "rimekin", "inhale", "blow");
    }

    public static AttributeSupplier.Builder rimeMother() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 120.0)
                .add(Attributes.MOVEMENT_SPEED, 0.23)
                .add(Attributes.ATTACK_DAMAGE, 9.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.6)
                .add(Attributes.FOLLOW_RANGE, 32.0);
    }

    Chill verb() {
        return verb;
    }

    @Override
    protected BossParts.Spec partSpec() {
        return RimekinParts.RIME_MOTHER;
    }

    @Override
    protected void registerGoals() {
        verb = new Chill(this);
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
        return 0.5F;
    }

    /**
     * <b>Chill.</b> With her target in sight within {@link #REACH} blocks she draws breath for {@link #TELL} ticks,
     * then blows for {@link #BLOW}: each tick, every player within reach whom she can see, who can freeze (no
     * leather on) and does not stand in firelight gains {@link #FROST} ticks of freezing, up to {@link #OVER} past
     * frozen through (a body thaws two a tick, so the frost climbs at three and is whole in about
     * two and a half seconds). Vanilla does the rest: the slowing, the shiver, the damage. She rests {@link #REST} ticks.
     */
    static final class Chill extends Goal {
        static final int TELL = 20, BLOW = 80, REST = 160, FROST = 5, OVER = 10;
        static final double REACH = 10.0;
        private final RimeMotherEntity mother;
        private int wait, blow, rest;

        Chill(RimeMotherEntity mother) {
            this.mother = mother;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        /** Whether her breath takes hold of {@code who}: seen, able to freeze, and not warmed by a fire. */
        boolean reaches(LivingEntity who) {
            return who.canFreeze() && mother.hasLineOfSight(who) && !RimekinFauna.warm(mother.level(), who.blockPosition());
        }

        @Override
        public boolean canUse() {
            if (rest > 0) {
                rest -= 2; // canUse runs every other tick
                return false;
            }
            LivingEntity target = mother.getTarget();
            return target != null && target.isAlive() && !mother.broken(RimekinParts.CROWN)
                    && mother.distanceTo(target) <= REACH && mother.hasLineOfSight(target);
        }

        @Override
        public boolean canContinueToUse() {
            return (wait > 0 || blow > 0) && mother.isAlive() && !mother.broken(RimekinParts.CROWN);
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            wait = TELL;
            blow = 0;
            mother.getNavigation().stop();
            mother.tell();
            mother.playSound(SoundEvents.POWDER_SNOW_BREAK, 2.0F, 0.5F);
        }

        @Override
        public void tick() {
            mother.getNavigation().stop();
            LivingEntity target = mother.getTarget();
            if (target != null) mother.face(target.position());
            if (wait > 0) {
                if (--wait == 0) {
                    blow = BLOW;
                    mother.act();
                }
                return;
            }
            Vec3 mouth = mother.getEyePosition();
            for (Player near : mother.playersNear(mother.position(), REACH, REACH)) {
                if (blow % 4 == 0) {
                    Vec3 to = near.getEyePosition().subtract(mouth);
                    for (int step = 1; step <= 4; step++) mother.puff(ParticleTypes.SNOWFLAKE, mouth.add(to.scale(step / 4.0)), 2, 0.2);
                }
                if (reaches(near)) {
                    near.setTicksFrozen(Math.min(near.getTicksRequiredToFreeze() + OVER, near.getTicksFrozen() + FROST));
                }
            }
            if (blow % 20 == 0) mother.playSound(SoundEvents.POWDER_SNOW_STEP, 2.0F, 0.5F);
            if (--blow <= 0) rest = REST;
        }

        @Override
        public void stop() {
            wait = 0;
            blow = 0;
            if (rest <= 0) rest = REST / 2;
        }
    }
}

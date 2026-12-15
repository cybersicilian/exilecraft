package com.cybersicilian.exile_frontier.wilds;

import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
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
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;

/**
 * The Whiteout (docs/plans/mob-rosters.md, Act 3; {@code Nivilatens caecus}, skirmisher, Acts 3-5): a low white
 * hunter the colour of the weather. Its verb is <b>veil</b>: while snow falls on it, or it stands in powder snow, it
 * cannot be seen at all ({@link #veiled}, its pose), and only its breath shows, a puff of white every {@link #BREATH}
 * ticks. The answers: fight it under a roof or a clear sky, where no snow falls; or bring fire, since block light of
 * {@link #LIGHT} or more where it stands (a torch set down, a campfire, a lantern) shows it, as does setting it alight.
 */
public class WhiteoutEntity extends RingBeast {
    static final int LOOK = 5, BREATH = 30, LIGHT = 8;

    public WhiteoutEntity(EntityType<? extends WhiteoutEntity> type, Level level) {
        super(type, level, "whiteout", "breathe", "lunge");
    }

    public static AttributeSupplier.Builder whiteout() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 24.0)
                .add(Attributes.MOVEMENT_SPEED, 0.32)
                .add(Attributes.ATTACK_DAMAGE, 5.0)
                .add(Attributes.FOLLOW_RANGE, 28.0);
    }

    @Override
    protected BossParts.Spec partSpec() {
        return RimekinParts.WHITEOUT;
    }

    /** The veil hides it; it does not hold it still. */
    @Override
    boolean stillWhilePosed() {
        return false;
    }

    /** Whether it is hidden now: snow on it and no firelight (the same as {@link #posed()}; the renderer may read either). */
    public boolean veiled() {
        return posed();
    }

    /** Whether the weather where it stands would hide it: falling snow or powder snow, no fire on it or by it. */
    boolean hidden() {
        return (isInPowderSnow || RimekinFauna.snowing(level(), blockPosition())) && !isOnFire()
                && level().getBrightness(LightLayer.BLOCK, blockPosition()) < LIGHT;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new FloatGoal(this));
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.2, true));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide) return;
        if (tickCount % LOOK == 0) {
            boolean hide = hidden();
            if (hide != posed()) {
                setPosed(hide);
                puff(ParticleTypes.SNOWFLAKE, position().add(0.0, getBbHeight() * 0.5, 0.0), 12, 0.4);
            }
            setInvisible(hide); // vanilla's own flag, so it is hidden even before the renderer reads the pose
        }
        if (tickCount % BREATH == 0) breathe();
    }

    /** Its breath: the tell, and the one thing of it that shows through the veil. */
    void breathe() {
        Vec3 ahead = Vec3.directionFromRotation(0.0F, getYHeadRot()).scale(getBbWidth() * 0.5 + 0.4);
        tell();
        puff(ParticleTypes.CLOUD, position().add(ahead.x, getBbHeight() * 0.7, ahead.z), 3, 0.1);
        playSound(SoundEvents.POWDER_SNOW_STEP, 0.6F, 0.6F);
    }

    /** Its bite is the act. */
    @Override
    public boolean doHurtTarget(Entity victim) {
        act();
        return super.doHurtTarget(victim);
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return null; // it is known by its breath
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.SNOW_HIT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.SNOW_BREAK;
    }
}

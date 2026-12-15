package com.cybersicilian.exile_frontier.wilds;

import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomFlyingGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * The Gleaner (docs/plans/mob-rosters.md; {@code Spicilegus gregarius}, swarm, Acts 0-2): a dun field bird that
 * comes by day, in a flock, for ripening crops and not for the player ({@link GleanerGlean}). It never attacks.
 * A scarecrow, a blow on any one of them, or anyone walking in among them puts the whole flock up.
 *
 * <p>Its kin the Gallows Bird (skirmisher, Acts 1-3), which eats a carcass before it is carved, is wave 2.
 */
public class GleanerEntity extends WildBeast {
    /** Set in {@link #registerGoals}, which the Mob constructor calls: no initializer, so it keeps that value. */
    private GleanerGlean verb;

    public GleanerEntity(EntityType<? extends GleanerEntity> type, Level level) {
        super(type, level, "gleaner", "peck", "flush");
        moveControl = new FlyingMoveControl(this, 20, true);
        setNoGravity(true);
    }

    public static AttributeSupplier.Builder gleaner() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 5.0)
                .add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.FLYING_SPEED, 0.55)
                .add(Attributes.ATTACK_DAMAGE, 0.5)
                .add(Attributes.FOLLOW_RANGE, 20.0);
    }

    GleanerGlean verb() {
        return verb;
    }

    /** Flies toward {@code at} at {@code speed} times its flying speed. */
    void flyTo(Vec3 at, double speed) {
        getMoveControl().setWantedPosition(at.x, at.y, at.z, speed);
    }

    @Override
    protected BossParts.Spec partSpec() {
        return LandfallParts.GLEANER;
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        FlyingPathNavigation nav = new FlyingPathNavigation(this, level);
        nav.setCanOpenDoors(false);
        nav.setCanFloat(true);
        nav.setCanPassDoors(true);
        return nav;
    }

    @Override
    protected void registerGoals() {
        verb = new GleanerGlean(this);
        goalSelector.addGoal(2, verb);
        goalSelector.addGoal(5, new WaterAvoidingRandomFlyingGoal(this, 0.8));
    }

    /** A blow on one puts the whole flock up. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hit = super.hurt(source, amount);
        if (hit && !level().isClientSide) GleanerGlean.scatter(this);
        return hit;
    }

    /** Night sends the flock off: it is a bird of the day. */
    @Override
    public void aiStep() {
        super.aiStep();
        if (!level().isClientSide && tickCount % 100 == 0 && !level().isDay() && !isPersistenceRequired()) discard();
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.PARROT_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.PARROT_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.PARROT_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return 0.7F + (random.nextFloat() - 0.5F) * 0.2F;
    }
}

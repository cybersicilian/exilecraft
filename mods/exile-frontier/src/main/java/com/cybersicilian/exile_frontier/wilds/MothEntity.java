package com.cybersicilian.exile_frontier.wilds;

import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomFlyingGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * An ember moth (docs/plans/mob-rosters.md; roster.json family {@code ember_moth}): a grey night moth that comes to
 * flame as others do and, unlike others, beats it out.
 * <ul>
 *   <li><b>Cindermoth</b> ({@code Flammivora extinguens}, swarm, Acts 0-1): flies to the nearest fire, settles on it
 *   and beats it out, ignoring the player ({@link CindermothSmother}). Struck once, it falls.</li>
 *   <li><b>Duskwing</b> ({@code F. umbratilis}, skirmisher, Acts 0-2): circles at the edge of the firelight and
 *   dives only at someone standing in the dark ({@link DuskwingDive}).</li>
 * </ul>
 * Break a Duskwing's wings ({@link LandfallParts#WINGS}) and it is grounded: it can only crawl and bite.
 */
public class MothEntity extends WildBeast {
    /** Set in {@link #registerGoals}, which the Mob constructor calls: no initializer, so it keeps that value. */
    private Goal verb;

    public MothEntity(EntityType<? extends MothEntity> type, Level level) {
        super(type, level, "ember_moth", type == LandfallFauna.DUSKWING.get() ? "shriek" : "rattle",
                type == LandfallFauna.DUSKWING.get() ? "dive" : "smother");
        moveControl = new FlyingMoveControl(this, 20, true);
        setNoGravity(true);
    }

    /** The Cindermoth: palm-sized; one blow from anything fells it. */
    public static AttributeSupplier.Builder cindermoth() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 4.0)
                .add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.FLYING_SPEED, 0.5)
                .add(Attributes.ATTACK_DAMAGE, 0.5)
                .add(Attributes.FOLLOW_RANGE, 24.0);
    }

    /** The Duskwing: a span as long as an arm, quick and thin-bodied. */
    public static AttributeSupplier.Builder duskwing() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 16.0)
                .add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.FLYING_SPEED, 0.6)
                .add(Attributes.ATTACK_DAMAGE, 3.0)
                .add(Attributes.FOLLOW_RANGE, 28.0);
    }

    public boolean dives() {
        return getType() == LandfallFauna.DUSKWING.get();
    }

    public boolean grounded() {
        return broken(LandfallParts.WINGS);
    }

    Goal verb() {
        return verb;
    }

    /** Flies toward {@code at} at {@code speed} times its flying speed. */
    void flyTo(Vec3 at, double speed) {
        getMoveControl().setWantedPosition(at.x, at.y, at.z, speed);
    }

    @Override
    protected BossParts.Spec partSpec() {
        return dives() ? LandfallParts.DUSKWING : LandfallParts.CINDERMOTH;
    }

    /** Torn wings: it falls and stays down. */
    @Override
    protected void onPartBroken(String zone, Vec3 at, @Nullable DamageSource source) {
        if (zone.equals(LandfallParts.WINGS)) ground();
    }

    private void ground() {
        setNoGravity(false);
        moveControl = new MoveControl(this);
        navigation = new GroundPathNavigation(this, level());
    }

    /** A Duskwing saved with torn wings is still grounded when it loads. */
    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (grounded()) ground();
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
        if (getType() == LandfallFauna.DUSKWING.get()) {
            verb = new DuskwingDive(this);
            goalSelector.addGoal(2, verb);
            goalSelector.addGoal(3, new GroundedBite(this));
            targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        } else {
            // The Cindermoth has no quarrel with anyone: it wants the fire.
            verb = new CindermothSmother(this);
            goalSelector.addGoal(2, verb);
        }
        goalSelector.addGoal(5, new WaterAvoidingRandomFlyingGoal(this, 0.8));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
    }

    /** A grounded Duskwing bites; one on the wing never closes but by its dive. */
    private static final class GroundedBite extends MeleeAttackGoal {
        private final MothEntity moth;

        GroundedBite(MothEntity moth) {
            super(moth, 1.0, true);
            this.moth = moth;
        }

        @Override
        public boolean canUse() {
            return moth.grounded() && super.canUse();
        }
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return dives() ? SoundEvents.BAT_AMBIENT : null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.BAT_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.BAT_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return dives() ? 0.6F : 1.6F;
    }
}

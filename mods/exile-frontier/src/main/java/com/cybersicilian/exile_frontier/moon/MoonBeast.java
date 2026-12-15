package com.cybersicilian.exile_frontier.moon;

import com.cybersicilian.exile_frontier.boss.parts.PartedMob;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * What the Moon's fauna share (#2654): a parted GeckoLib body whose model is its family's ({@code regolith_skipper},
 * {@code moon_ram}), idle and walk loops, and two one-shot clips its verb plays: the <b>tell</b> (crouch, lowered head,
 * rearing) and the <b>act</b> (leap, charge, stamp), sent to clients as entity events.
 */
public abstract class MoonBeast extends PartedMob implements GeoEntity {
    static final byte TELL = 71, ACT = 72;
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final String family, tellClip, actClip;

    protected MoonBeast(EntityType<? extends MoonBeast> type, Level level, String family, String tellClip, String actClip) {
        super(type, level);
        this.family = family;
        this.tellClip = tellClip;
        this.actClip = actClip;
    }

    /** Plays the tell (server: to everyone watching). */
    void tell() {
        level().broadcastEntityEvent(this, TELL);
    }

    /** Plays the act. */
    void act() {
        level().broadcastEntityEvent(this, ACT);
    }

    /** Whether a zone of its body has broken (its verb weakens). */
    boolean broken(String zone) {
        return parts().broken(zone);
    }

    /** A blow of {@code weight} times its attack damage on {@code victim}, as its own melee. True when it landed. */
    boolean strike(LivingEntity victim, float weight) {
        return victim.hurt(damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * weight);
    }

    /** The slip of what it stands on now (a block's friction), which its next tick's drag takes; 1 off the ground. */
    double slip() {
        if (!onGround()) return 1.0;
        BlockPos below = getBlockPosBelowThatAffectsMyMovement();
        return level().getBlockState(below).getFriction(level(), below, this);
    }

    /** GameTests: its own goals stop, so a test drives its verb alone (its body, gravity and drag still work). */
    void quietForTest() {
        goalSelector.removeAllGoals(goal -> true);
        targetSelector.removeAllGoals(goal -> true);
    }

    /** Turns body and head to face {@code at}. */
    void face(Vec3 at) {
        getLookControl().setLookAt(at.x, at.y, at.z);
        double dx = at.x - getX(), dz = at.z - getZ();
        if (dx * dx + dz * dz < 1.0E-4) return;
        float yaw = (float) (Math.atan2(dz, dx) * (180.0 / Math.PI)) - 90.0F;
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == TELL) triggerAnim("action", "tell");
        else if (id == ACT) triggerAnim("action", "act");
        else super.handleEntityEvent(id);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        String clip = "animation." + family + ".";
        RawAnimation idle = RawAnimation.begin().thenLoop(clip + "idle"), walk = RawAnimation.begin().thenLoop(clip + "walk");
        controllers.add(new AnimationController<>(this, "move", 3, state -> state.setAndContinue(state.isMoving() ? walk : idle)));
        controllers.add(new AnimationController<>(this, "action", 0, state -> PlayState.STOP)
                .triggerableAnim("tell", RawAnimation.begin().thenPlay(clip + tellClip))
                .triggerableAnim("act", RawAnimation.begin().thenPlay(clip + actClip)));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}

package com.cybersicilian.exile_frontier.wilds;

import com.cybersicilian.exile_frontier.boss.parts.PartedMob;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * What the wild fauna share (#2487), in the Moon fauna's pattern ({@code moon/MoonBeast}): a parted GeckoLib body
 * whose model is its family's ({@code wall_skink}, {@code rootling}, {@code thornback}, {@code stonewasp},
 * {@code ash_kite}), idle and walk loops, and two one-shot clips its verb plays: the <b>tell</b> and the <b>act</b>,
 * sent to clients as entity events. Each form names its own pair of clips.
 */
public abstract class WildBeast extends PartedMob implements GeoEntity {
    static final byte TELL = 71, ACT = 72;
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final String family, tellClip, actClip;

    protected WildBeast(EntityType<? extends WildBeast> type, Level level, String family, String tellClip, String actClip) {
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

    /** Whether a zone of its body has broken (its verb weakens or is lost). */
    boolean broken(String zone) {
        return parts().broken(zone);
    }

    /** A blow of {@code weight} times its attack damage on {@code victim}, as its own melee. True when it landed. */
    boolean strike(LivingEntity victim, float weight) {
        return victim.hurt(damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * weight);
    }

    /** GameTests: its own goals stop, so a test drives its verb alone (its body, gravity and drag still work). */
    void quietForTest() {
        goalSelector.removeAllGoals(goal -> true);
        targetSelector.removeAllGoals(goal -> true);
    }

    /** Turns body and head to face {@code at}. */
    void face(Vec3 at) {
        getLookControl().setLookAt(at.x, at.y, at.z);
        turnTo(at, 0.0F);
    }

    /** Turns body and head to face {@code at}, turned a further {@code off} degrees (180: its back to it). */
    void turnTo(Vec3 at, float off) {
        double dx = at.x - getX(), dz = at.z - getZ();
        if (dx * dx + dz * dz < 1.0E-4) return;
        float yaw = (float) (Math.atan2(dz, dx) * (180.0 / Math.PI)) - 90.0F + off;
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    /**
     * Throws itself in one arc that comes down on {@code mark} in {@code flight} ticks under its own gravity and drag
     * (the Moon skippers' leap; {@link LeapArc}).
     */
    void leapTo(Vec3 mark, int flight) {
        Vec3 from = position();
        double dx = mark.x - from.x, dz = mark.z - from.z, d = Math.sqrt(dx * dx + dz * dz);
        LeapArc.Launch launch = LeapArc.to(d, Math.max(0.0, mark.y - from.y), flight, Math.max(0.005, getGravity()), slip());
        setDeltaMovement(d < 1.0E-3 ? 0.0 : dx / d * launch.across(), launch.up(), d < 1.0E-3 ? 0.0 : dz / d * launch.across());
        hasImpulse = true;
    }

    /** The slip of what it stands on now (a block's friction), which its next tick's drag takes; 1 off the ground. */
    double slip() {
        if (!onGround()) return 1.0;
        BlockPos below = getBlockPosBelowThatAffectsMyMovement();
        return level().getBlockState(below).getFriction(level(), below, this);
    }

    /** Living players within {@code reach} of {@code at} on the flat and {@code height} of it up or down. */
    List<Player> playersNear(Vec3 at, double reach, double height) {
        return level().getEntitiesOfClass(Player.class, new AABB(at, at).inflate(reach, height, reach),
                p -> p.isAlive() && !p.isSpectator() && !p.isCreative()
                        && Math.hypot(p.getX() - at.x, p.getZ() - at.z) <= reach);
    }

    /** Server: {@code count} particles spread {@code spread} round {@code at}. */
    void puff(ParticleOptions particle, Vec3 at, int count, double spread) {
        if (level() instanceof ServerLevel level) {
            level.sendParticles(particle, at.x, at.y, at.z, count, spread, spread * 0.5, spread, 0.02);
        }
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

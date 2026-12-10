package com.cybersicilian.exile_frontier.client.model;

import net.minecraft.client.animation.AnimationChannel;
import net.minecraft.client.animation.Keyframe;
import net.minecraft.client.animation.KeyframeAnimations;

/**
 * Short builders for vanilla keyframe animations ({@link net.minecraft.client.animation.AnimationDefinition}), so a
 * model's animation table reads as times and angles. Times are seconds, angles degrees, positions model pixels.
 */
public final class Keys {
    private static final AnimationChannel.Interpolation SMOOTH = AnimationChannel.Interpolations.CATMULLROM;
    /**
     * How far limb swing runs per block walked: {@code LivingEntity#updateWalkAnimation} feeds it four times the
     * distance moved each tick, which holds below a quarter block a tick (past that the walk speed caps at 1).
     */
    private static final float SWING_PER_BLOCK = 4.0F;

    private Keys() {
    }

    /**
     * The {@code maxAnimationSpeed} for {@code HierarchicalModel#animateWalk} that plays a walk loop of
     * {@code loopSeconds} once per {@code strideBlocks} of ground, so planted feet keep pace with the ground instead of
     * sliding under a body that glides past them.
     */
    public static float pace(float loopSeconds, float strideBlocks) {
        return loopSeconds * 1000.0F / (50.0F * SWING_PER_BLOCK * strideBlocks);
    }

    /**
     * The {@code animationScaleFactor} for {@code HierarchicalModel#animateWalk} that reaches the full swing at a walk
     * of {@code blocksPerTick}; slower mobs otherwise only ever play a sliver of their keyframes.
     */
    public static float fullSwingAt(float blocksPerTick) {
        return 1.0F / (SWING_PER_BLOCK * blocksPerTick);
    }

    /** A rotation keyframe. */
    public static Keyframe rot(float time, float x, float y, float z) {
        return new Keyframe(time, KeyframeAnimations.degreeVec(x, y, z), SMOOTH);
    }

    /** A position keyframe. */
    public static Keyframe pos(float time, float x, float y, float z) {
        return new Keyframe(time, KeyframeAnimations.posVec(x, y, z), SMOOTH);
    }

    /** A uniform-ish scale keyframe. */
    public static Keyframe scale(float time, float x, float y, float z) {
        return new Keyframe(time, KeyframeAnimations.scaleVec(x, y, z), SMOOTH);
    }

    public static AnimationChannel rotation(Keyframe... frames) {
        return new AnimationChannel(AnimationChannel.Targets.ROTATION, frames);
    }

    public static AnimationChannel position(Keyframe... frames) {
        return new AnimationChannel(AnimationChannel.Targets.POSITION, frames);
    }

    public static AnimationChannel scaling(Keyframe... frames) {
        return new AnimationChannel(AnimationChannel.Targets.SCALE, frames);
    }
}

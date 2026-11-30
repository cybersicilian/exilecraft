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

    private Keys() {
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

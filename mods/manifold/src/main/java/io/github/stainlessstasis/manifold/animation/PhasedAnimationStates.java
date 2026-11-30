package io.github.stainlessstasis.manifold.animation;

import net.minecraft.world.entity.AnimationState;

public class PhasedAnimationStates {
    public final AnimationState idle = new AnimationState();
    public final AnimationState startup = new AnimationState();
    public final AnimationState loop = new AnimationState();
    public final AnimationState cooldown = new AnimationState();

    public void copyFrom(PhasedAnimationStates other) {
        copy(other.idle, idle);
        copy(other.startup, startup);
        copy(other.loop, loop);
        copy(other.cooldown, cooldown);
    }

    /**
     * 1.21.1 port: 26.1's {@code AnimationState.getTimeInMillis(ageInTicks)}, the time since start: the time banked
     * at the last update plus the time since it (1.21.1 moves lastTime forward on every update).
     */
    public static long timeInMillis(AnimationState state, float ageInTicks) {
        if (!state.isStarted()) return 0;
        return state.accumulatedTime + ((long) (ageInTicks * 50f) - state.lastTime);
    }

    // 1.21.1 port: AnimationState has no copyFrom here (fields opened by accesstransformer.cfg).
    /** 1.21.1 port: 26.1's {@code to.copyFrom(from)}. */
    public static void copy(AnimationState from, AnimationState to) {
        to.lastTime = from.lastTime;
        to.accumulatedTime = from.accumulatedTime;
    }
}
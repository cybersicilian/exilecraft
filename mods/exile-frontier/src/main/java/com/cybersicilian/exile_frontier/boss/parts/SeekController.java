package com.cybersicilian.exile_frontier.boss.parts;

import java.util.function.ToDoubleFunction;
import net.minecraft.world.entity.Entity;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.animation.Animation;
import software.bernie.geckolib.animation.AnimationController;

/**
 * A GeckoLib controller whose one-shot clips start where the server has them, not from their first frame: a client
 * that begins watching part way through (it came into tracking range mid-fall) seeks the clip to the tick
 * {@link #seek} gives for it, the tick the server pins its hitboxes at ({@link StancePose}). A clip seen from its cue
 * starts from the top as usual: it seeks only when it is more than {@link #LATE} ticks behind. Looping clips are left
 * to {@link WorldClockController}.
 */
public class SeekController<T extends Entity & GeoAnimatable> extends AnimationController<T> {
    /** Ticks behind the server a one-shot may start before it seeks: about a transition's blend. */
    public static final double LATE = 8.0;

    /** The tick a one-shot clip (by its full name, {@code animation.<model>.<clip>}) stands at now, or NaN for none. */
    private final ToDoubleFunction<String> seek;

    public SeekController(T animatable, String name, int transitionTicks, ToDoubleFunction<String> seek,
            AnimationStateHandler<T> handler) {
        super(animatable, name, transitionTicks, handler);
        this.seek = seek;
    }

    @Override
    protected double adjustTick(double tick) {
        if (shouldResetTick && getAnimationState() == State.RUNNING && currentAnimation != null
                && currentAnimation.loopType() != Animation.LoopType.LOOP) {
            double at = seek.applyAsDouble(currentAnimation.animation().name());
            if (at > LATE && at < currentAnimation.animation().length()) {
                tickOffset = tick - at; // the clip runs on from where the server has it
                shouldResetTick = false;
                return at;
            }
        }
        return super.adjustTick(tick);
    }
}

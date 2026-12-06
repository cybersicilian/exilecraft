package com.cybersicilian.exile_frontier.boss.parts;

import net.minecraft.world.entity.Entity;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.animation.Animation;
import software.bernie.geckolib.animation.AnimationController;

/**
 * A GeckoLib controller whose looping clips run on the world clock: each loop starts at the game time modulo its
 * length, the point {@link BossParts} poses the boss's hitboxes at on the server. Every client then draws a spinning
 * ring or a swinging maul where its hitbox stands, however late it began watching. Use it for a parted boss's idle
 * and walk controller. One-shot clips keep their own start, since the server plays them on the same cue, and the
 * blend into a loop is GeckoLib's as usual.
 */
public class WorldClockController<T extends Entity & GeoAnimatable> extends AnimationController<T> {
    public WorldClockController(T animatable, String name, int transitionTicks, AnimationStateHandler<T> handler) {
        super(animatable, name, transitionTicks, handler);
    }

    @Override
    protected double adjustTick(double tick) {
        if (shouldResetTick && getAnimationState() == State.RUNNING && currentAnimation != null
                && currentAnimation.loopType() == Animation.LoopType.LOOP) {
            double length = currentAnimation.animation().length();
            if (length > 0) {
                // The loop's start lands where the world clock is in it (the tick's fraction is the frame's).
                double phase = (animatable.level().getGameTime() + tick - Math.floor(tick)) % length;
                tickOffset = tick - phase;
                shouldResetTick = false;
                return phase;
            }
        }
        return super.adjustTick(tick);
    }
}

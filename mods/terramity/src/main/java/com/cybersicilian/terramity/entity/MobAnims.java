package com.cybersicilian.terramity.entity;

import net.minecraft.world.entity.LivingEntity;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;

/**
 * Terramity's three GeckoLib controllers, shared by every ported mob: {@code movement} (idle or walk, and a death
 * clip while dying), {@code attacking} (the melee swing) and {@code procedure} (the one-shot moves a boss starts on
 * the server). Upstream synced a string and copied it on the client; here the moves are GeckoLib triggerable
 * animations, started with {@link GeoEntity#triggerAnim(String, String)} on controller {@link #PROCEDURE}.
 *
 * @param idle      looping idle clip
 * @param walk      looping walk clip
 * @param attack    melee swing clip, or null for none
 * @param death     clip played while dying, or null to keep idling
 * @param transition blend ticks between clips (4 for the gnomes, 0 for the bosses)
 * @param moves     one-shot clips the server may trigger
 */
public record MobAnims(String idle, String walk, String attack, String death, int transition, String... moves) {
    public static final String PROCEDURE = "procedure";

    public <T extends LivingEntity & GeoEntity> void register(T mob, AnimatableManager.ControllerRegistrar controllers) {
        RawAnimation idleClip = RawAnimation.begin().thenLoop(idle);
        RawAnimation walkClip = RawAnimation.begin().thenLoop(walk);
        RawAnimation deathClip = death == null ? null : RawAnimation.begin().thenPlayAndHold(death);
        controllers.add(new AnimationController<>(mob, "movement", transition, state -> {
            if (mob.isDeadOrDying()) return deathClip == null ? PlayState.STOP : state.setAndContinue(deathClip);
            if (isProcedureRunning(mob)) return PlayState.STOP;
            return state.setAndContinue(state.isMoving() && Math.abs(state.getLimbSwingAmount()) >= 0.15F ? walkClip : idleClip);
        }));
        if (attack != null) {
            RawAnimation attackClip = RawAnimation.begin().thenPlay(attack);
            controllers.add(new AnimationController<>(mob, "attacking", transition, state -> {
                if (mob.swinging) return state.setAndContinue(attackClip);
                state.getController().forceAnimationReset();
                return PlayState.STOP;
            }));
        }
        AnimationController<T> procedure = new AnimationController<>(mob, PROCEDURE, transition, state -> PlayState.STOP);
        for (String move : moves) procedure.triggerableAnim(move, RawAnimation.begin().thenPlay(move));
        controllers.add(procedure);
    }

    /** Whether a triggered move is still playing (the idle and walk loops give way to it, as upstream's did). */
    private static <T extends LivingEntity & GeoEntity> boolean isProcedureRunning(T mob) {
        AnimationController<?> c = mob.getAnimatableInstanceCache().getManagerForId(mob.getId())
                .getAnimationControllers().get(PROCEDURE);
        return c != null && c.isPlayingTriggeredAnimation();
    }
}

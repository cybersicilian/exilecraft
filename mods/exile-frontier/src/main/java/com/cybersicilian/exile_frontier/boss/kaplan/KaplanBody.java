package com.cybersicilian.exile_frontier.boss.kaplan;

import com.cybersicilian.exile_frontier.boss.BossFx;
import com.cybersicilian.exile_frontier.boss.kaplan.KaplanEntity.Mode;
import net.minecraft.world.entity.EntityEvent;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;

/**
 * Kaplan's clips (#2067; {@code tools/textures/boss_drafts/kaplan_clips.py}, docs/bosses/23-kaplan.md § Animations),
 * kept beside his entity so it holds only his behaviour. Two controllers: "move" plays what his mode is (kneeling,
 * standing or striding, brought low and hauling out on the side his plunged foot is, the Fall, the Climb), and "action"
 * plays each blow on its cue, with no blend, so a clip's frame t shows t after the server's cue: the plant, the Felling
 * Stroke (it bites 1.75 s in, at the end of {@link KaplanAxe#TELL}), the axe stuck and wrenched free, the rise when the
 * fight wakes him, and his death. A mode that takes his feet from under him cuts whatever blow was playing.
 */
public final class KaplanBody {
    private KaplanBody() {
    }

    /** A blow's clip and the entity event that cues it (docs/bosses/23-kaplan.md, Animations: events 70 to 96). */
    public enum Cue {
        PLANT("plant", 70), RISE("rise", 71), FELL("fell", 72), STUCK("axe_stuck", 73), WRENCH("axe_wrench", 74);

        final String clip;
        final byte event;

        Cue(String clip, int event) {
            this.clip = clip;
            this.event = (byte) event;
        }
    }

    private static RawAnimation clip(String name) {
        return RawAnimation.begin().thenPlay("animation.kaplan." + name);
    }

    private static RawAnimation held(String name) {
        return RawAnimation.begin().thenPlayAndHold("animation.kaplan." + name);
    }

    private static RawAnimation loop(String name) {
        return RawAnimation.begin().thenLoop("animation.kaplan." + name);
    }

    private static final RawAnimation IDLE = loop("idle"), WALK = loop("walk"), KNEEL = loop("kneel");
    private static final RawAnimation LOW_LEFT = held("low_left"), LOW_RIGHT = held("low_right");
    private static final RawAnimation HAUL_LEFT = held("haul_left"), HAUL_RIGHT = held("haul_right");
    private static final RawAnimation FALL = held("fall"), CLIMB = held("climb");

    /** What his mode plays: the feet's side is the plunged foot's (1 left, 2 right). */
    private static RawAnimation moving(KaplanEntity him, boolean moving) {
        boolean left = Math.round(him.feet().z) != 2;
        return switch (him.mode()) {
            case KNEEL -> KNEEL;
            case STAND -> moving ? WALK : IDLE;
            case LOW -> left ? LOW_LEFT : LOW_RIGHT;
            case HAUL -> left ? HAUL_LEFT : HAUL_RIGHT;
            case FALLEN -> FALL;
            case CLIMB -> CLIMB;
        };
    }

    static void register(KaplanEntity him, AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(BossFx.on(new AnimationController<>(him, "move", 5,
                state -> state.setAndContinue(moving(him, state.isMoving())))));
        AnimationController<KaplanEntity> action = new AnimationController<>(him, "action", 0, state -> PlayState.STOP);
        for (Cue cue : Cue.values()) {
            action.triggerableAnim(cue.clip, cue == Cue.STUCK ? loop(cue.clip) : clip(cue.clip));
        }
        action.triggerableAnim("death", held("death"));
        controllers.add(BossFx.on(action));
    }

    /** Server: plays {@code cue} on every client watching him, and on his part hitboxes so they follow it. */
    static void cue(KaplanEntity him, Cue cue) {
        him.level().broadcastEntityEvent(him, cue.event);
        him.parts().play(cue.clip);
    }

    /** Client: plays the clip entity event {@code id} names. True when the event was one of his. */
    static boolean play(KaplanEntity him, byte id) {
        for (Cue cue : Cue.values()) {
            if (id == cue.event) {
                him.triggerAnim("action", cue.clip);
                return true;
            }
        }
        if (id == EntityEvent.DEATH) him.triggerAnim("action", "death");
        return false;
    }

    /** Client: his mode changed. Off his feet, the blow he was making is gone. */
    static void moded(KaplanEntity him, Mode mode) {
        if (mode != Mode.STAND) {
            // Null names no clip in particular: whichever blow the action controller is playing stops.
            him.getAnimatableInstanceCache().getManagerForId(him.getId()).stopTriggeredAnimation((String) null);
        }
    }
}

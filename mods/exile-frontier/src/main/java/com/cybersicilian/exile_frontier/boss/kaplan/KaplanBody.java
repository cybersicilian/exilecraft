package com.cybersicilian.exile_frontier.boss.kaplan;

import com.cybersicilian.exile_frontier.boss.BossFx;
import com.cybersicilian.exile_frontier.boss.kaplan.KaplanEntity.Mode;
import net.minecraft.world.entity.EntityEvent;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;

import java.util.EnumMap;
import java.util.Map;

/**
 * Kaplan's clips (#2067, #2202; {@code tools/textures/boss_drafts/kaplan_clips.py} and {@code kaplan_moves.py},
 * docs/bosses/23-kaplan.md § Animations), kept beside his entity so it holds only his behaviour. Four controllers:
 * "move" plays what his mode is (kneeling, standing or striding, brought low and hauling out on the side his plunged foot
 * is, the Fall, the Climb); then one per actor, each playing its blows on their cues with no blend, so a clip's frame t
 * shows t after the server's cue. "axe" plays the Axe's (the plant, the Felling Stroke, the stick and the wrench, the
 * Swath, the Hook, the Stamp, the Felling Run, the Cleave), the rise and his death; "hand" the Hand's (the shed, the Grab,
 * the Palm, the Rake, the Swat, the cages, the Ember Fan), after the axe so it wins his left arm; "clamp" the Clamp's
 * (the Vent, the Coal Lob, the Belch, the Charcoal Rain), last. Each actor's clips key only its own bones, so the hand
 * can close on a player while the axe draws back. From phase 2 his left hand is off the haft: the Felling Stroke and the
 * Swath play their one-handed clips, and the hand holds his left fist at his hip ({@code hand_rest}) whenever it has
 * nothing else to do on his feet, except through the Cleave, which takes both hands again. A mode that takes his feet
 * from under him cuts every blow that was playing.
 */
public final class KaplanBody {
    private KaplanBody() {
    }

    /** The controllers his blows play on, one per actor (docs/bosses/23-kaplan.md, Attacks: three actors at once). */
    public enum Actor {
        AXE("axe"), HAND("hand"), CLAMP("clamp");

        final String controller;

        Actor(String controller) {
            this.controller = controller;
        }
    }

    /**
     * A blow's clip, its actor and the entity event that cues it (docs/bosses/23-kaplan.md, Animations: events 70 to
     * 96). {@code oneHanded} names the clip it plays from phase 2, his left hand off the haft, when it has one.
     */
    public enum Cue {
        PLANT("plant", 70, Actor.AXE), RISE("rise", 71, Actor.AXE), FELL("fell", "fell_one", 72, Actor.AXE),
        STUCK("axe_stuck", 73, Actor.AXE), WRENCH("axe_wrench", 74, Actor.AXE),
        SWATH("swath", "swath_one", 75, Actor.AXE), HOOK("hook", 76, Actor.AXE), STAMP("stamp", 77, Actor.AXE),
        FELLING_RUN("felling_run", 78, Actor.AXE), CLEAVE("cleave", 79, Actor.AXE),
        GRAB_REACH("grab_reach", 80, Actor.HAND), GRAB_HOLD("grab_hold", 81, Actor.HAND),
        GRAB_THROW("grab_throw", 82, Actor.HAND), PALM("palm", 83, Actor.HAND), RAKE("rake", 84, Actor.HAND),
        SWAT("swat", 85, Actor.HAND), CAGE_WRENCH("cage_wrench", 86, Actor.HAND),
        CAGE_THROW("cage_throw", 87, Actor.HAND), EMBER_FAN("ember_fan", 88, Actor.HAND),
        VENT("vent", 89, Actor.CLAMP), COAL_LOB("coal_lob", 90, Actor.CLAMP), BELCH("belch", 91, Actor.CLAMP),
        CHARCOAL_RAIN("charcoal_rain", 92, Actor.CLAMP), SHED("shed", 95, Actor.HAND);

        final String clip;
        final String oneHanded;
        final byte event;
        final Actor actor;

        Cue(String clip, String oneHanded, int event, Actor actor) {
            this.clip = clip;
            this.oneHanded = oneHanded;
            this.event = (byte) event;
            this.actor = actor;
        }

        Cue(String clip, int event, Actor actor) {
            this(clip, null, event, actor);
        }

        /** The clip it plays on {@code him} now: the one-handed one from phase 2, if it has one. */
        String clipFor(KaplanEntity him) {
            return oneHanded != null && him.phase() >= 2 ? oneHanded : clip;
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
    private static final RawAnimation HAND_REST = loop("hand_rest");
    /** The Cleave, by identity: through it the hand leaves his left arm to the axe. */
    private static final RawAnimation CLEAVE = clip("cleave");

    /** What his mode plays: the feet's side is the plunged foot's (1 left, 2 right). */
    private static RawAnimation moving(KaplanEntity him, boolean moving) {
        boolean left = Math.round(him.feet().z) != 2;
        return switch (him.mode()) {
            case KNEEL -> KNEEL;
            case STAND -> moving ? WALK : IDLE;
            case LOW -> left ? LOW_LEFT : LOW_RIGHT;
            case HAUL -> left ? HAUL_LEFT : HAUL_RIGHT;
            case FALLEN -> FALL;
            case CLIMB, HANG -> CLIMB; // the hang's own clip (last_hang) is art owed: he hangs as he climbs
        };
    }

    /** How cue {@code name}'s clip is played: the stick loops until the wrench; every other blow plays once. */
    private static RawAnimation playing(Cue cue, String name) {
        return switch (cue) {
            case STUCK -> loop(name);
            case CLEAVE -> CLEAVE;
            default -> clip(name);
        };
    }

    static void register(KaplanEntity him, AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(BossFx.on(new AnimationController<>(him, "move", 5,
                state -> state.setAndContinue(moving(him, state.isMoving())))));
        Map<Actor, AnimationController<KaplanEntity>> actors = new EnumMap<>(Actor.class);
        AnimationController<KaplanEntity> axe = new AnimationController<>(him, Actor.AXE.controller, 0,
                state -> PlayState.STOP);
        actors.put(Actor.AXE, axe);
        // From phase 2 his free left hand rests in a fist on his feet, unless the Cleave has both hands on the haft.
        actors.put(Actor.HAND, new AnimationController<>(him, Actor.HAND.controller, 0, state ->
                him.phase() >= 2 && him.mode() == Mode.STAND && axe.getTriggeredAnimation() != CLEAVE
                        ? state.setAndContinue(HAND_REST) : PlayState.STOP));
        actors.put(Actor.CLAMP, new AnimationController<>(him, Actor.CLAMP.controller, 0, state -> PlayState.STOP));
        for (Cue cue : Cue.values()) {
            AnimationController<KaplanEntity> on = actors.get(cue.actor);
            on.triggerableAnim(cue.clip, playing(cue, cue.clip));
            if (cue.oneHanded != null) on.triggerableAnim(cue.oneHanded, playing(cue, cue.oneHanded));
        }
        axe.triggerableAnim("death", held("death"));
        for (AnimationController<KaplanEntity> each : actors.values()) controllers.add(BossFx.on(each));
    }

    /**
     * Server: plays {@code cue} on every client watching him, and on his part hitboxes so they follow it: the Axe's as
     * his move (one at a time, each cutting the last), the Hand's and the Clamp's each on a track of its own, cutting
     * none.
     */
    static void cue(KaplanEntity him, Cue cue) {
        him.level().broadcastEntityEvent(him, cue.event);
        if (cue.actor == Actor.AXE) him.parts().play(cue.clipFor(him));
        else him.parts().hold(cue.clipFor(him));
    }

    /** Client: plays the clip entity event {@code id} names. True when the event was one of his. */
    static boolean play(KaplanEntity him, byte id) {
        for (Cue cue : Cue.values()) {
            if (id == cue.event) {
                him.triggerAnim(cue.actor.controller, cue.clipFor(him));
                return true;
            }
        }
        if (id == EntityEvent.DEATH) him.triggerAnim(Actor.AXE.controller, "death");
        return false;
    }

    /** Client: his mode changed. Off his feet, every blow he was making is gone. */
    static void moded(KaplanEntity him, Mode mode) {
        if (mode != Mode.STAND) {
            // Null names no clip in particular: whatever blow any controller is playing stops.
            him.getAnimatableInstanceCache().getManagerForId(him.getId()).stopTriggeredAnimation((String) null);
        }
    }
}

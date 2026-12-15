package com.cybersicilian.exile_frontier.boss.archon;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.BossFx;
import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import com.cybersicilian.exile_frontier.boss.parts.Gait;
import com.cybersicilian.exile_frontier.boss.parts.Kneel;
import com.cybersicilian.exile_frontier.boss.parts.Limbs;
import com.cybersicilian.exile_frontier.boss.parts.WorldClockController;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.level.block.Blocks;
import org.joml.Vector3f;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;

/**
 * The Archon's rig in one place (docs/bosses/22-archon.md § Model, § Animations): bone, clip, sound and particle names
 * as {@code tools/textures/boss_drafts/archon_build.py} and {@code archon_clips.py} write them; his parts
 * ({@link #PARTS}); and his GeckoLib controllers. The Count's fifteen lamps are dimmed by the model from the synced
 * count, never by a clip, so "only the right post lit" always reads the same.
 */
public final class ArchonRig {
    private ArchonRig() {
    }

    static final String MODEL = "archon";
    public static final int LAMPS = 15;
    public static final String SHELL = "shell", LEFT_WING = "left_wing", RIGHT_WING = "right_wing", HEAD = "head",
            FORK_TINES = "fork_tines", VISOR = "visor", PANEL_DIGIT = "panel_digit", BODY = "body", FORK = "fork",
            LEFT_FOREARM = "left_forearm", LEFT_SHIN = "left_shin", RIGHT_SHIN = "right_shin";

    public static String lamp(int n) {
        return "lamp_" + n;
    }

    // ---- clips (animation.archon.<clip>) ----
    static final String IDLE = "idle", WALK = "walk", DEATH = "death", COUNTED_OUT = "counted_out";
    /** Ticks of the clips the fight times its beats by. */
    public static final int WAKE_TICKS = 80, ITERATION_TICKS = 140, DEATH_TICKS = 120, COUNTED_SEIZE = 20, COUNTED_KILL = 58;
    /** The Count: a lamp goes out every {@link #COUNT_STEP} ticks; the Take at {@link #TAKE_AT} lamps, the Put back at 0. */
    static final int COUNT_STEP = 20, TAKE_AT = 5;
    /** The lamps light one every {@link #LIGHT_STEP} ticks (60 in all) before the Count runs down again. */
    static final int LIGHT_STEP = 4;

    /** His clips by entity event (70 on, in the plan's order; 82 the wake, 83 the finisher, 84 his hurt flinch, 85
     * the fork's ring from his knees once a shin is gone). */
    enum Act {
        TUNING_STROKE("tuning_stroke"), STROKE_RETURN("stroke_return"), RING_DOWN("ring_down"), VENT_CALL("vent_call"),
        TAKE("take"), PUT_BACK("put_back"), SEAL_DRAW("seal_draw"), LONG_STEP("long_step"), POINT_CRADLE("point_cradle"),
        ITERATION_ONE("iteration_one"), STARFALL("starfall"), OVER_AGAIN("over_again"), WAKE("wake"),
        COUNTED_OUT(ArchonRig.COUNTED_OUT), FLINCH("flinch"), KNEEL_STRIKE(Kneel.STRIKE);

        final String clip;
        final byte event;

        Act(String clip) {
            this.clip = clip;
            this.event = (byte) (70 + ordinal());
        }
    }

    // ---- zones ----
    static final float LEG_SHARE = 0.06F, LEG_SLOW = 0.45F;
    /**
     * The shell takes blows for his back and comes off in Iteration One (by script, never by damage); its glass wings
     * crack off; the breather is weak. His left forearm breaks to a stump, the Long Fork snaps in his fist, and a shin
     * broken at the knee brings him down on it.
     */
    static final BossParts.Spec PARTS = new BossParts.Spec(ExileFrontier.id(MODEL), 1.0F,
            List.of(BossParts.Hitbox.of(BODY), BossParts.Hitbox.of(HEAD), BossParts.Hitbox.of(SHELL),
                    BossParts.Hitbox.of(LEFT_WING), BossParts.Hitbox.of(RIGHT_WING), BossParts.Hitbox.of(LEFT_FOREARM),
                    BossParts.Hitbox.of(FORK), BossParts.Hitbox.of(LEFT_SHIN), BossParts.Hitbox.of(RIGHT_SHIN),
                    BossParts.Hitbox.of("coat_tail", BODY)), // the coat's tail takes blows for his body, never breaks
            // The body zone takes plain blows and never breaks; without it the body and coat-tail boxes named a zone
            // the Spec refuses at load ("unknown zone"). The shell's share is one no blow reaches before he dies, so
            // only Iteration One breaks it (BossParts.shatter): at a share of 0 a zone never breaks at all, shatter
            // left it be and the shell's hitbox stood on after he had stepped out of it (found by reading, 2026-12-15).
            List.of(BossParts.Zone.breaks(BODY, 1.0F, 0.0F, 1.0F), BossParts.Zone.breaks(SHELL, 0.8F, 10.0F, 0.0F),
                    BossParts.Zone.breaks(LEFT_WING, 1.0F, 0.08F, 0.0F).chips(Blocks.GLASS.defaultBlockState()),
                    BossParts.Zone.breaks(RIGHT_WING, 1.0F, 0.08F, 0.0F).chips(Blocks.GLASS.defaultBlockState()),
                    BossParts.Zone.weak(HEAD, 1.3F),
                    BossParts.Zone.breaks(LEFT_FOREARM, 1.0F, 0.07F, 0.0F),
                    BossParts.Zone.breaks(FORK, 0.9F, 0.08F, 0.0F).chips(Blocks.CHAIN.defaultBlockState()),
                    BossParts.Zone.breaks(LEFT_SHIN, 0.9F, LEG_SHARE, 0.0F),
                    BossParts.Zone.breaks(RIGHT_SHIN, 0.9F, LEG_SHARE, 0.0F)),
            Blocks.POLISHED_DEEPSLATE.defaultBlockState(), SoundEvents.CHAIN_HIT, SoundEvents.GLASS_BREAK);

    /**
     * What his limbs make (Limbs): the left hand calls the vents and draws the seal (the Count's Take and Put back are
     * the pods', never his hand's); the Long Fork makes every stroke, the ring, the vault, the cradle point and
     * Starfall. A shin broken at the knee brings him down on it (Kneel): no vault from a knee. Both lost, he stays on
     * both knees and drags himself (he doesn't fall: the shell on his back holds him upright).
     */
    static final Limbs LIMBS = Limbs.declare(PARTS.model(), Limbs.builder()
            .arm(LEFT_FOREARM, Act.VENT_CALL.clip, Act.SEAL_DRAW.clip)
            .held(FORK, Act.TUNING_STROKE.clip, Act.STROKE_RETURN.clip, Act.RING_DOWN.clip, Act.LONG_STEP.clip,
                    Act.POINT_CRADLE.clip, Act.STARFALL.clip, Kneel.STRIKE)
            .kneels(LEG_SLOW, LEFT_SHIN, RIGHT_SHIN, Act.LONG_STEP.clip)
            .build());

    // ---- sounds (exile_frontier:boss.archon.<name>; vanilla stand-ins until his own are recorded) ----

    static final String S_RELAY = "boss.archon.relay", S_TAKE = "boss.archon.take", S_PUT_BACK = "boss.archon.put_back",
            S_WAKE = "boss.archon.wake", S_DEATH = "boss.archon.death", S_COUNT_LIGHT = "boss.archon.count_light",
            S_FORK_HUM = "boss.archon.fork_hum", S_STROKE = "boss.archon.stroke", S_RING = "boss.archon.ring",
            S_STAR_FALL = "boss.archon.star_fall", S_STAR_IMPACT = "boss.archon.star_impact",
            S_LONG_STEP = "boss.archon.long_step", S_WINCH = "boss.archon.cradle_winch",
            S_SEAL_DRAW = "boss.archon.seal_draw", S_SEAL_RISE = "boss.archon.seal_rise",
            S_PATTERN_BREAK = "boss.archon.pattern_break", S_WINGS = "boss.archon.wings",
            S_SPENT_STEP = "mob.spent_iteration.step", S_SPENT_HUG = "mob.spent_iteration.hug",
            S_SPENT_CRUMBLE = "mob.spent_iteration.crumble";

    // ---- particles (boss_particles/archon.json) ----

    static final String P_TONE = "fork_tone", P_RIME = "rime_flake", P_LAMP = "lamp_spark", P_SEAL = "seal_line",
            P_DUST = "pod_dust";
    static final DustParticleOptions FROST = new DustParticleOptions(new Vector3f(0.85F, 0.93F, 1.0F), 1.2F);
    private static final Map<String, ParticleOptions> FX = new ConcurrentHashMap<>();

    static ParticleOptions fx(String name) {
        return FX.computeIfAbsent(name, n -> {
            try {
                return BossParticles.of(MODEL).get(n);
            } catch (IllegalStateException missing) {
                return FROST;
            }
        });
    }

    // ---- controllers ----

    private static String anim(String clip) {
        return "animation." + MODEL + "." + clip;
    }

    private static final RawAnimation LOOP_IDLE = RawAnimation.begin().thenLoop(anim(IDLE));
    private static final RawAnimation LOOP_WALK = RawAnimation.begin().thenLoop(anim(WALK));

    /**
     * His idle or walk on "move" (on a knee, his arm braces and crutches: Gait.base), one action clip at a time by
     * entity event with no blend, and last his legs' controller, so a lost shin keeps him on that knee whatever he does
     * above it (Kneel, #2093).
     */
    static void register(ArchonEntity archon, AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new WorldClockController<>(archon, "move", 5, state -> state.setAndContinue(
                Gait.base(archon, MODEL, state, LOOP_IDLE, archon.revealing() ? LOOP_IDLE : LOOP_WALK))));
        AnimationController<ArchonEntity> action = new AnimationController<>(archon, "action", 0, state -> PlayState.STOP);
        for (Act act : Act.values()) action.triggerableAnim(act.clip, RawAnimation.begin().thenPlay(anim(act.clip)));
        action.triggerableAnim(DEATH, RawAnimation.begin().thenPlayAndHold(anim(DEATH)));
        controllers.add(BossFx.on(action)); // tones, rime, lamp sparks, the seal: boss_drafts/archon.effects.json
        controllers.add(Kneel.controller(archon, MODEL));
    }

    static boolean play(ArchonEntity archon, byte id) {
        for (Act act : Act.values()) {
            if (id == act.event) {
                archon.triggerAnim("action", act.clip);
                return true;
            }
        }
        if (id == EntityEvent.DEATH) archon.triggerAnim("action", DEATH);
        return false;
    }
}

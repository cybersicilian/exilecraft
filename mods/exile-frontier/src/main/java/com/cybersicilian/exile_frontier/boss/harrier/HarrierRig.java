package com.cybersicilian.exile_frontier.boss.harrier;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.BossFx;
import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import com.cybersicilian.exile_frontier.boss.parts.Limbs;
import com.cybersicilian.exile_frontier.boss.parts.WorldClockController;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;

/**
 * The Iron Harrier's rig (docs/bosses/15-iron-harrier.md § Model and § Animations, #3001): its bones, part zones,
 * clips, sounds and particles, and the controllers that play them. The model ({@code geo/entity/iron_harrier.geo.json},
 * #2079) is an iron hull on four sail-wings of four panels each, a tail fan, two talons, a bomb bay and a glass eye
 * under a brass visor.
 *
 * <p>Zones (22 of 32): the hull (hull, prow, beak) ×{@link #HULL_FLYING} in flight and ×{@link #HULL_FLOORED} floored;
 * the eye ×{@link #EYE_HIT} floored only (in flight its visor covers it, so its hitbox refuses the blow); each of the
 * sixteen sail panels on its own pool of {@link #SAIL_SHARE}, torn away when broken (a wing with all four torn lowers
 * the stall line a row, {@link #tornWings}); the bay ×{@link #BAY_HIT} while open, nothing shut; the talons and the
 * tail ×1. The talons and tail do break now: they hang straight off the hull with no leg chain, and the bake leaves a
 * stump on each (the 2026-12-09 animation audit held them for the model's leg pass; #2094). Each talon's claws break
 * off at {@link #TALON_SHARE} and the tail's vanes at {@link #TAIL_SHARE}: with both talons clawless it rakes nothing
 * ({@link #canRake}), and without its tail it cannot brake out of a dive, so it pulls up slow and low ({@link #LIMBS},
 * {@code IronHarrierEntity.pullOut}).
 */
final class HarrierRig {
    private HarrierRig() {
    }

    static final String MODEL = "iron_harrier";
    static final float SCALE = 1.0F;

    // ---- bones and zones ----
    static final String HULL = "hull", EYE = "eye", BAY = "bay", TAIL = "tail";
    static final String CLAWS_L = "talon_l_claws", CLAWS_R = "talon_r_claws";
    static final float TALON_SHARE = 0.04F, TAIL_SHARE = 0.05F;
    static final String[] WINGS = {"fl", "fr", "bl", "br"};
    static final int PANELS = 4;
    static final float HULL_FLYING = 0.5F, HULL_FLOORED = 1.5F, EYE_HIT = 2.0F, BAY_HIT = 1.5F, SAIL_SHARE = 0.025F;

    static String sail(String wing, int panel) {
        return "sail_" + wing + "_" + panel;
    }

    static final BossParts.Spec PARTS = parts();

    private static BossParts.Spec parts() {
        List<BossParts.Hitbox> boxes = new ArrayList<>();
        List<BossParts.Zone> zones = new ArrayList<>();
        for (String b : List.of("hull", "prow", "beak")) boxes.add(BossParts.Hitbox.of(b, HULL));
        zones.add(BossParts.Zone.breaks(HULL, 1.0F, 0.0F, 1.0F));
        boxes.add(BossParts.Hitbox.of("eye", EYE));
        zones.add(BossParts.Zone.breaks(EYE, EYE_HIT, 0.0F, EYE_HIT).chips(Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState()));
        for (String w : WINGS) {
            for (int i = 0; i < PANELS; i++) {
                boxes.add(BossParts.Hitbox.of(sail(w, i)));
                zones.add(BossParts.Zone.breaks(sail(w, i), 1.0F, SAIL_SHARE, 0.0F).chips(Blocks.WHITE_WOOL.defaultBlockState()));
            }
        }
        boxes.add(BossParts.Hitbox.of("bay_l", BAY));
        boxes.add(BossParts.Hitbox.of("bay_r", BAY));
        zones.add(BossParts.Zone.breaks(BAY, BAY_HIT, 0.0F, BAY_HIT));
        boxes.add(BossParts.Hitbox.of("talon_l", CLAWS_L));
        boxes.add(BossParts.Hitbox.of("talon_r", CLAWS_R));
        zones.add(BossParts.Zone.breaks(CLAWS_L, 1.0F, TALON_SHARE, 0.0F));
        zones.add(BossParts.Zone.breaks(CLAWS_R, 1.0F, TALON_SHARE, 0.0F));
        boxes.add(BossParts.Hitbox.of(TAIL));
        zones.add(BossParts.Zone.breaks(TAIL, 1.0F, TAIL_SHARE, 0.0F));
        return new BossParts.Spec(ExileFrontier.id(MODEL), SCALE, List.copyOf(boxes), List.copyOf(zones),
                Blocks.IRON_BLOCK.defaultBlockState(), SoundEvents.CHAIN_HIT, SoundEvents.WOOL_BREAK);
    }

    /**
     * What its lost limbs cost it (#2094). A talon without its claws still hangs, and it reels as each breaks; the rake
     * needs one clawed talon ({@link #canRake}). The tail is its air brake: lost, it comes out of a dive slow and low.
     * Its speed is its flight's own, so the tail's slow is nominal.
     */
    static final Limbs LIMBS = Limbs.declare(PARTS.model(), Limbs.builder()
            .arm("talon_l_claws")
            .arm("talon_r_claws")
            .tail("tail", 0.0F)
            .build());

    /** Whether it can still rake: one talon at least keeps its claws. */
    static boolean canRake(Predicate<String> broken) {
        return !(broken.test(CLAWS_L) && broken.test(CLAWS_R));
    }

    /** How many wings have all four panels torn, by which zones {@code broken} says are gone. */
    static int tornWings(Predicate<String> broken) {
        int torn = 0;
        for (String w : WINGS) {
            boolean all = true;
            for (int i = 0; i < PANELS && all; i++) all = broken.test(sail(w, i));
            if (all) torn++;
        }
        return torn;
    }

    /**
     * What a blow on {@code zone} is multiplied by before its zone's own hitzone, or 0 when its hitbox refuses it: the
     * hull is armoured in flight and bared floored, the eye is shut behind its visor in flight, the bay is shut but over
     * a bomb run.
     */
    static float scale(String zone, boolean floored, boolean bayOpen) {
        return switch (zone) {
            case HULL -> floored ? HULL_FLOORED : HULL_FLYING;
            case EYE -> floored ? 1.0F : 0.0F;
            case BAY -> bayOpen ? 1.0F : 0.0F;
            default -> 1.0F;
        };
    }

    // ---- clips (animation.iron_harrier.<clip>) and their ticks (the plan's table) ----
    static final int CLIMB_TICKS = 40, STALL_TICKS = 20, TUMBLE_TICKS = 30, RIGHT_TICKS = 20, STOOP_TELL = 24,
            STOOP_DIVE = 10, RAKE_TELL = 16, BAY_TELL = 20, BOMB_GAP = 10, DOWNBEAT_TELL = 20, GRAPNEL_TELL = 24,
            RAM_TICKS = 40, IRIS_TICKS = 120, SUMMON_TICKS = 100, DEATH_TICKS = 120;
    /** Floored, by phase (one, two, Dissonant's three), and alone. */
    static final int[] FLOORED_TICKS = {100, 80, 60};
    static final int FLOORED_SOLO = 140;

    static int flooredTicks(int phase, int crowd) {
        if (crowd <= 1) return FLOORED_SOLO;
        return FLOORED_TICKS[Math.max(0, Math.min(FLOORED_TICKS.length - 1, phase - 1))];
    }

    /** How a clip plays: once, held on its last frame, or looping until the next. */
    enum Loop { ONCE, HOLD, LOOP }

    /** What the clients play by entity event: the plan's events 70 to 81, and the grapnel's drag and reel after. */
    enum Act {
        CLIMB("climb", 70, Loop.ONCE), STALL("stall", 71, Loop.ONCE), TUMBLE("tumble", 72, Loop.HOLD),
        FLOORED("floored", 73, Loop.LOOP), RIGHT("right", 74, Loop.ONCE), STOOP("stoop", 75, Loop.ONCE),
        RAKE("rake", 76, Loop.ONCE), BOMB_RUN("bomb_run", 77, Loop.ONCE), DOWNBEAT("downbeat", 78, Loop.ONCE),
        IRIS_RAM("iris_ram", 79, Loop.ONCE), GRAPNEL("grapnel", 80, Loop.HOLD), SUMMON("summon", 81, Loop.ONCE),
        GRAPNEL_DRAG("grapnel_drag", 83, Loop.LOOP), GRAPNEL_REEL("grapnel_reel", 84, Loop.ONCE);

        final String clip;
        final byte event;
        final Loop loop;

        Act(String clip, int event, Loop loop) {
            this.clip = clip;
            this.event = (byte) event;
            this.loop = loop;
        }
    }

    // ---- sounds (exile_frontier:boss.iron_harrier.<name>, sounds.json: vanilla stand-ins until its own .ogg) ----
    static final String S_BEAT = "beat", S_CLIMB = "climb", S_HORN = "stall_horn", S_TUMBLE = "tumble",
            S_CRASH = "crash", S_FLOORED = "floored", S_STOOP = "stoop", S_RAKE = "rake", S_BAY = "bay", S_BOMB = "bomb",
            S_DOWNBEAT = "downbeat", S_IRIS = "iris", S_GRAPNEL = "grapnel", S_AFTERBURNER = "afterburner",
            S_DEATH = "death";

    static void sound(Level level, Vec3 at, String name, float volume, float pitch) {
        BossSound.play(level, at, "boss." + MODEL + "." + name, volume, pitch);
    }

    // ---- particles (boss_particles/iron_harrier.json) ----
    static final String P_SOOT = "soot", P_THREAD = "thread", P_SPARK = "spark", P_SMOKE = "smoke", P_DUST = "dust",
            P_FLAME = "flame", P_FLAK = "flak";
    /** Tells on the floor: a ring of pale dust under its stoops, bombs and downbeats. */
    static final DustParticleOptions TELL = new DustParticleOptions(new Vector3f(0.82F, 0.74F, 0.58F), 1.6F);
    /** The stall line, in the signal lamps' colours: red while it will climb, amber while it gets its air back. */
    static final DustParticleOptions LINE_RED = new DustParticleOptions(new Vector3f(0.95F, 0.12F, 0.1F), 2.0F);
    static final DustParticleOptions LINE_AMBER = new DustParticleOptions(new Vector3f(1.0F, 0.66F, 0.1F), 2.0F);
    /** Dissonant's burning wake: a lane of blue fire. */
    static final DustParticleOptions WAKE = new DustParticleOptions(new Vector3f(0.35F, 0.6F, 1.0F), 1.4F);
    private static final Map<String, ParticleOptions> FX = new ConcurrentHashMap<>();

    /** Its own particle {@code name}; its tell dust until its set ships, never a crash mid-fight. */
    static ParticleOptions fx(String name) {
        return FX.computeIfAbsent(name, n -> {
            try {
                return BossParticles.of(MODEL).get(n);
            } catch (IllegalStateException missing) {
                return TELL;
            }
        });
    }

    // ---- controllers ----

    private static String anim(String clip) {
        return "animation." + MODEL + "." + clip;
    }

    private static final RawAnimation LOOP_BEAT = RawAnimation.begin().thenLoop(anim("beat"));
    private static final RawAnimation LOOP_GLIDE = RawAnimation.begin().thenLoop(anim("glide"));
    private static final RawAnimation LOOP_BURN = RawAnimation.begin().thenLoop(anim("burn"));
    /** Airspeed (blocks a tick) at which the beat plays at its own 12-tick pace. */
    static final double CRUISE = 0.6;

    /**
     * The wings' beat on its own loop whose pace follows the synced airspeed (slowing as a climb runs out, a glide when
     * it barely moves); still while it lies floored or tumbles, when the action clip beats them. Dissonant's burn on a
     * loop of its own. One action clip at a time by entity event, with no blend.
     */
    static void register(IronHarrierEntity harrier, AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new WorldClockController<>(harrier, "beat", 5, state -> {
            if (harrier.grounded()) return PlayState.STOP;
            double speed = harrier.airspeed();
            if (speed < 0.08) return state.setAndContinue(LOOP_GLIDE);
            state.getController().setAnimationSpeed(Math.max(0.5, Math.min(1.8, 0.6 + speed / CRUISE * 0.6)));
            return state.setAndContinue(LOOP_BEAT);
        }));
        controllers.add(new WorldClockController<>(harrier, "burn", 0,
                state -> harrier.phase() >= 3 ? state.setAndContinue(LOOP_BURN) : PlayState.STOP));
        AnimationController<IronHarrierEntity> action = new AnimationController<>(harrier, "action", 0, state -> PlayState.STOP);
        for (Act act : Act.values()) {
            RawAnimation raw = switch (act.loop) {
                case ONCE -> RawAnimation.begin().thenPlay(anim(act.clip));
                case HOLD -> RawAnimation.begin().thenPlayAndHold(anim(act.clip));
                case LOOP -> RawAnimation.begin().thenLoop(anim(act.clip));
            };
            action.triggerableAnim(act.clip, raw);
        }
        action.triggerableAnim("death", RawAnimation.begin().thenPlayAndHold(anim("death")));
        controllers.add(BossFx.on(action)); // soot, threads, sparks, smoke, dust: iron_harrier.effects.json
    }

    /** Client: plays the clip entity event {@code id} names. True when the event was one of its acts. */
    static boolean play(IronHarrierEntity harrier, byte id) {
        for (Act act : Act.values()) {
            if (id == act.event) {
                harrier.triggerAnim("action", act.clip);
                return true;
            }
        }
        if (id == EntityEvent.DEATH) harrier.triggerAnim("action", "death");
        return false;
    }
}

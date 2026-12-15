package com.cybersicilian.exile_frontier.boss.prism;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.BossFx;
import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import com.cybersicilian.exile_frontier.boss.parts.WorldClockController;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.IntStream;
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
 * The Prism Choir's rig in one place (docs/bosses/19-prism-choir.md § Model, § Animations): its bone, clip, sound and
 * particle names as {@code tools/textures/boss_drafts/prism_choir_rig.py} and {@code prism_choir_clips.py} write them,
 * so a rename is one edit here; its monster parts ({@link #PARTS}); and its GeckoLib controllers.
 *
 * <p>The hoop turns once round in its idle, on the world clock ({@link WorldClockController}), and the server poses the
 * bells' hitboxes from the same clip ({@link BossParts}), so a bell is hit where it is drawn. To sing a bell at a
 * mirror the whole body turns (its yaw), never the hoop alone. Each bell has its own aim, fire and crack clips
 * ({@code hymn_aim_N}, {@code hymn_fire_N}, {@code crack_N}): one event each, {@link Bellwise}.
 */
public final class PrismChoirRig {
    private PrismChoirRig() {
    }

    /** The model, {@code geo/entity/prism_choir.geo.json}, and the scale its renderer draws it at. */
    static final String MODEL = "prism_choir";
    static final float SCALE = 1.0F;

    // ---- bones ----
    public static final int BELL_COUNT = 8;
    public static final String HOOP = "hoop", HEART = "heart", KEY = "key";

    /** Bell {@code n}'s bone, and the zone of the same name. */
    public static String bell(int n) {
        return "bell_" + n;
    }

    /** Bell {@code n}'s tint band (glows while it sings) and its floating clapper (dims while the Choir is unvoiced). */
    public static String band(int n) {
        return "bell_" + n + "_band";
    }

    public static String clapper(int n) {
        return "bell_" + n + "_clapper";
    }

    static final List<String> BELLS = IntStream.range(0, BELL_COUNT).mapToObj(PrismChoirRig::bell).toList();

    // ---- clips (animation.prism_choir.<clip>) ----
    static final String IDLE = "idle", DESCEND = "descend", UNVOICED = "unvoiced", RISING_CHORD = "rising_chord",
            INVERT = "invert", OCTAVE = "octave", SHATTER = "shatter", KEYNOTE = "keynote", KEYNOTE_REEL = "keynote_reel",
            FLARE = "flare", SWEEP = "sweep", SWEEP_TWIN = "sweep_twin", HELD_NOTE = "held_note", DEATH = "death",
            STAGGER = "stagger", SPLIT = "split";
    /** Blocks its lowest point hangs over the floor below its anchor (prism_choir_clips.py FLOOR, the choreo's "aloft"):
     * the Unvoiced droop and the hoop's fall reach the floor and no further. */
    static final double ALOFT = 4.0;
    /** The descend clip's length: the reveal holds it this long (the plan's 100 ticks). */
    static final int DESCEND_TICKS = 100;
    /** Ticks of each per-bell clip, and of the shared ones the fight times its blows by. */
    public static final int HYMN_AIM_TICKS = 50, HYMN_FIRE_TICKS = 30, CRACK_TICKS = 10, INVERT_TICKS = 60, OCTAVE_TICKS = 220,
            SHATTER_TICKS = 60, KEYNOTE_TICKS = 70, FLARE_TICKS = 40, DEATH_TICKS = 60;
    /** Ticks into {@link #HELD_NOTE} the note takes hold (the finisher's seize), and when it shatters them. */
    static final int HELD_NOTE_SEIZE = 20, HELD_NOTE_KILL = 50;

    // ---- zones ----
    /** A bell takes the blow at its own share of the Choir's health and never breaks to blows: only a returned beam
     * silences and shatters one ({@code shatter}). The heart is the Choir's own box. */
    static final float BELL_HIT = 1.0F, HEART_HIT = 1.0F;
    /**
     * A bell's share: one no blow reaches before the Choir dies, so only the fight itself breaks it
     * ({@link BossParts#shatter}), as Kaplan's scripted parts are. At a share of 0 a zone is one that never breaks at
     * all, and {@code shatter} leaves it be: no bell ever burst, in the Octave or after two returns (the Octave's two
     * GameTests counted 0 bells gone on every run, 2026-12-15).
     */
    private static final float BELL_SHARE = 10.0F;

    static final BossParts.Spec PARTS = parts();

    private static BossParts.Spec parts() {
        List<BossParts.Hitbox> boxes = new ArrayList<>();
        List<BossParts.Zone> zones = new ArrayList<>();
        for (String bell : BELLS) {
            boxes.add(BossParts.Hitbox.of(bell));
            zones.add(BossParts.Zone.breaks(bell, BELL_HIT, BELL_SHARE, 0.0F).chips(Blocks.GLASS.defaultBlockState()));
        }
        boxes.add(BossParts.Hitbox.of(HEART));
        zones.add(BossParts.Zone.breaks(HEART, HEART_HIT, 0.0F, 1.0F));
        return new BossParts.Spec(ExileFrontier.id(MODEL), SCALE, List.copyOf(boxes), List.copyOf(zones),
                Blocks.GLASS.defaultBlockState(), SoundEvents.AMETHYST_BLOCK_HIT, SoundEvents.GLASS_BREAK);
    }

    /** The clips every client plays by entity event, one at a time on its "action" controller (events 70 to 81). */
    enum Act {
        DESCEND(PrismChoirRig.DESCEND, 70), UNVOICED(PrismChoirRig.UNVOICED, 71), RISING_CHORD(PrismChoirRig.RISING_CHORD, 72),
        INVERT(PrismChoirRig.INVERT, 73), OCTAVE(PrismChoirRig.OCTAVE, 74), SHATTER(PrismChoirRig.SHATTER, 75),
        KEYNOTE(PrismChoirRig.KEYNOTE, 76), KEYNOTE_REEL(PrismChoirRig.KEYNOTE_REEL, 77), FLARE(PrismChoirRig.FLARE, 78),
        SWEEP(PrismChoirRig.SWEEP, 79), HELD_NOTE(PrismChoirRig.HELD_NOTE, 80), SWEEP_TWIN(PrismChoirRig.SWEEP_TWIN, 81),
        /** A bell shattered: the ring lurches and rights itself. */
        STAGGER(PrismChoirRig.STAGGER, 90),
        /** (Dissonant, slice 2) the heart splits three ways and stays split. */
        SPLIT(PrismChoirRig.SPLIT, 91);

        final String clip;
        final byte event;

        Act(String clip, int event) {
            this.clip = clip;
            this.event = (byte) event;
        }
    }

    /** The clips each bell has its own of: event {@code base + n} plays {@code <name>_n} (events 82 to 89 and 104 to
     * 119; 100 to 103 are the finisher's, {@code BossFinisher#MARK} on). */
    enum Bellwise {
        HYMN_AIM("hymn_aim", 82), HYMN_FIRE("hymn_fire", 104), CRACK("crack", 112);

        final String name;
        final int base;

        Bellwise(String name, int base) {
            this.name = name;
            this.base = base;
        }

        String clip(int bell) {
            return name + "_" + bell;
        }

        byte event(int bell) {
            return (byte) (base + bell);
        }
    }

    // ---- sounds (exile_frontier:boss.prism_choir.<name>; vanilla stand-ins until its own are recorded) ----

    static final String S_DESCEND = "boss.prism_choir.descend", S_HYMN = "boss.prism_choir.hymn_aim",
            S_RETURNED = "boss.prism_choir.returned", S_CHORD = "boss.prism_choir.rising_chord",
            S_TOLL = "boss.prism_choir.bronze_toll", S_SHATTER = "boss.prism_choir.shatter",
            S_DEATH = "boss.prism_choir.death", S_SPLIT = "boss.prism_choir.split",
            S_SHARD_LIT = "boss.prism_choir.shard_lit", S_FLARE = "boss.prism_choir.flare";

    // ---- particles (boss_particles/prism_choir.json) ----

    static final String P_GLINT = "prism_glint", P_SHARD = "glass_shard", P_MOTE = "light_mote", P_RING = "chord_ring",
            P_SPARK = "key_spark";
    /** Until its set ships: frost white glass and Resonance light, never a crash mid-fight. */
    static final DustParticleOptions FROST = new DustParticleOptions(new Vector3f(0.95F, 0.96F, 0.97F), 1.4F);
    static final DustParticleOptions LIGHT = new DustParticleOptions(new Vector3f(0.87F, 0.92F, 1.0F), 1.2F);
    private static final Map<String, ParticleOptions> FX = new ConcurrentHashMap<>();

    /** Its own particle {@code name}, or its dust until the set ships. */
    static ParticleOptions fx(String name) {
        return FX.computeIfAbsent(name, n -> {
            try {
                return BossParticles.of(MODEL).get(n);
            } catch (IllegalStateException missing) {
                return n.equals(P_MOTE) || n.equals(P_SPARK) ? LIGHT : FROST;
            }
        });
    }

    // ---- controllers ----

    private static String anim(String clip) {
        return "animation." + MODEL + "." + clip;
    }

    private static final RawAnimation LOOP_IDLE = RawAnimation.begin().thenLoop(anim(IDLE));

    /**
     * Its controllers: the idle on the world clock (the hoop's turn, the clappers' ripple); one "action" clip at a time
     * by entity event with no blend, so frame t shows t after its cue, when the server lands the beat.
     */
    static void register(PrismChoirEntity choir, AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new WorldClockController<>(choir, "move", 5, state -> state.setAndContinue(LOOP_IDLE)));
        AnimationController<PrismChoirEntity> action = new AnimationController<>(choir, "action", 0, state -> PlayState.STOP);
        for (Act act : Act.values()) {
            RawAnimation raw = act == Act.UNVOICED || act == Act.SHATTER || act == Act.SPLIT
                    ? RawAnimation.begin().thenPlayAndHold(anim(act.clip)) : RawAnimation.begin().thenPlay(anim(act.clip));
            action.triggerableAnim(act.clip, raw);
        }
        for (Bellwise kind : Bellwise.values()) {
            for (int n = 0; n < BELL_COUNT; n++) {
                action.triggerableAnim(kind.clip(n), RawAnimation.begin().thenPlay(anim(kind.clip(n))));
            }
        }
        action.triggerableAnim(DEATH, RawAnimation.begin().thenPlayAndHold(anim(DEATH)));
        controllers.add(BossFx.on(action)); // glints, shards, motes, rings: boss_drafts/prism_choir.effects.json
    }

    /** Client: plays the clip entity event {@code id} names. True when the event was one of its acts. */
    static boolean play(PrismChoirEntity choir, byte id) {
        for (Act act : Act.values()) {
            if (id == act.event) {
                choir.triggerAnim("action", act.clip);
                return true;
            }
        }
        for (Bellwise kind : Bellwise.values()) {
            int n = id - kind.base;
            if (n >= 0 && n < BELL_COUNT) {
                choir.triggerAnim("action", kind.clip(n));
                return true;
            }
        }
        if (id == EntityEvent.DEATH) choir.triggerAnim("action", DEATH);
        return false;
    }
}

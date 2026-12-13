package com.cybersicilian.exile_frontier.boss.hollowstar;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.BossFx;
import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import net.minecraft.world.level.block.Blocks;
import org.joml.Vector3f;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;

/**
 * The Hollow Star's rig in one place (docs/bosses/20-hollow-star.md § Model, § Animations): its bone, clip, sound and
 * particle names as {@code tools/textures/boss_drafts/hollow_star_rig.py} and {@code hollow_star_clips.py} write them;
 * its monster parts ({@link #PARTS}: sixteen plates, four emblems, the heart); and its GeckoLib controllers.
 *
 * <p>The quarter turns are not a clip: the model turns {@code shell} to the synced facing from the turn's start tick
 * ({@code HollowStarGeoModel}), so one rig turns in 60 ticks (phase 1) or 40 (phase 2); the {@code turn} clip only
 * shakes it. The server poses the hitboxes from the clips alone, so {@link #solve} turns each face's hitboxes with the
 * shell: by the synced facing, and by where the key order seats that face ({@link HollowStarEntity#slot}).
 */
public final class HollowStarRig {
    private HollowStarRig() {
    }

    /** The model, {@code geo/entity/hollow_star.geo.json}, drawn at scale 2: the cube is 24 blocks. */
    static final String MODEL = "hollow_star";
    static final float SCALE = 2.0F;

    // ---- bones ----
    /** The four forces in the model's order: Motion faces north at rest, then Heat, Current, Light a quarter turn
     * each (the {@code face_<force>_turn} bones' rest yaws). */
    public enum Force {
        MOTION, HEAT, CURRENT, LIGHT;

        public final String id = name().toLowerCase(java.util.Locale.ROOT);

        public String face() {
            return "face_" + id;
        }

        public String plate(int k) {
            return face() + "_plate_" + k;
        }

        public String emblem() {
            return face() + "_emblem";
        }

        public String lit() {
            return face() + "_emblem_lit";
        }

        public String slit() {
            return face() + "_slit";
        }
    }

    public static final String SHELL = "shell", HEART = "heart", HEART_MID = "heart_mid";
    public static final int PLATES = 4;

    // ---- clips (animation.hollow_star.<clip>) ----
    static final String IDLE = "idle", TURN_TELL = "turn_tell", TURN = "turn", LANCE = "lance", CRACKING = "cracking",
            OPENING = "opening", TOP_LIFT = "top_lift", HEART_PULSE = "heart_pulse", LAST_STAR = "last_star",
            DEATH = "death";
    /** Ticks of the clips the fight times its beats by. */
    public static final int TURN_TELL_TICKS = 40, TURN_TICKS_P1 = 60, TURN_TICKS_P2 = 40, LANCE_TELL = 30,
            CRACKING_TICKS = 120, OPENING_TICKS = 160, OPENING_SLAM = 140, TOP_LIFT_TICKS = 60, LAST_STAR_TICKS = 60,
            DEATH_TICKS = 300;
    /** Ticks into the cast the Inhale takes hold of a spent player (the finisher's seize). */
    static final int DRAWN_SEIZE = 20;

    // ---- zones ----
    /** A plate holds one spill and pops out (its star leaves); an emblem holds three; the heart is phase 3's. */
    static final float PLATE_SHARE = 1.0F / 40.0F, EMBLEM_SHARE = 3.0F / 40.0F;

    static final BossParts.Spec PARTS = parts();

    private static BossParts.Spec parts() {
        List<BossParts.Hitbox> boxes = new ArrayList<>();
        List<BossParts.Zone> zones = new ArrayList<>();
        for (Force f : Force.values()) {
            for (int k = 0; k < PLATES; k++) {
                boxes.add(BossParts.Hitbox.of(f.plate(k)));
                zones.add(BossParts.Zone.breaks(f.plate(k), 1.0F, PLATE_SHARE, 0.0F));
            }
            boxes.add(BossParts.Hitbox.of(f.emblem()));
            zones.add(BossParts.Zone.breaks(f.emblem(), 1.0F, EMBLEM_SHARE, 0.0F));
        }
        boxes.add(BossParts.Hitbox.of(HEART));
        zones.add(BossParts.Zone.breaks(HEART, 1.0F, 0.0F, 1.0F));
        return new BossParts.Spec(ExileFrontier.id(MODEL), SCALE, List.copyOf(boxes), List.copyOf(zones),
                Blocks.BLACKSTONE.defaultBlockState(), SoundEvents.NETHERITE_BLOCK_HIT, SoundEvents.ANVIL_BREAK,
                HollowStarRig::solve);
    }

    /** The force whose face {@code bone} is on, or null (the heart). */
    static @Nullable Force force(String bone) {
        for (Force f : Force.values()) if (bone.startsWith(f.face())) return f;
        return null;
    }

    /**
     * Which way the faces' rest yaws step round the shell in the hitboxes' own frame (x to its left, z ahead): +1 when
     * the second face (Heat's seat in the model) rests to its right, -1 to its left. Read off that face's own posed
     * hitboxes while the shell is still, so it holds whichever way the model was built.
     */
    private static volatile int restStep = 1;

    /**
     * Turns a face's hitbox with the shell (#3200). The clips pose every face where the model seats it; the model then
     * turns the shell a quarter for each turn made and seats each face where the key order puts it
     * ({@code HollowStarGeoModel}), so the hitbox goes round the cube's axis by the same quarters: the face in seat
     * {@code s} stands {@code s - facing} quarters round from the front. The heart is not on the shell and stays.
     */
    static Vec3 solve(Mob boss, String bone, Vec3 posed) {
        Force f = force(bone);
        if (f == null || !(boss instanceof HollowStarEntity star)) return posed;
        if (f == Force.HEAT && !star.windingUp() && Math.abs(posed.x) > Math.abs(posed.z)) restStep = posed.x < 0 ? 1 : -1;
        int quarters = Math.floorMod(star.slot(f) - f.ordinal() - star.facing(), 4);
        Vec3 out = posed;
        for (int i = 0; i < quarters; i++) {
            out = restStep > 0 ? new Vec3(-out.z, out.y, out.x) : new Vec3(out.z, out.y, -out.x);
        }
        return out;
    }

    /** The clips every client plays by entity event, one at a time on its "action" controller (events 70 to 81; 90 its
     * wake, the summon). */
    enum Act {
        TURN_TELL(HollowStarRig.TURN_TELL, 70), CAST_MOTION("cast_motion", 71), CAST_HEAT("cast_heat", 72),
        CAST_CURRENT("cast_current", 73), CAST_LIGHT("cast_light", 74), LANCE(HollowStarRig.LANCE, 75),
        TURN(HollowStarRig.TURN, 76), CRACKING(HollowStarRig.CRACKING, 77), OPENING(HollowStarRig.OPENING, 78),
        TOP_LIFT(HollowStarRig.TOP_LIFT, 79), HEART_PULSE(HollowStarRig.HEART_PULSE, 80),
        LAST_STAR(HollowStarRig.LAST_STAR, 81), WAKE("wake", 90),
        /** A plate or emblem broken by the players' hits: the shell rocks back and rings. */
        STAGGER("stagger", 91);

        final String clip;
        final byte event;

        Act(String clip, int event) {
            this.clip = clip;
            this.event = (byte) event;
        }

        static Act cast(Force f) {
            return values()[CAST_MOTION.ordinal() + f.ordinal()];
        }

        boolean holds() {
            return this == OPENING || this == TOP_LIFT || this == LAST_STAR;
        }
    }

    /** Gaze at petal {@code n} (events 82-85), an emblem goes dark (86-89), plate {@code k} of a face pops out
     * (104-119; 100 to 103 are the finisher's). */
    static String gaze(int n) {
        return "gaze_" + n;
    }

    static String dark(Force f) {
        return "emblem_dark_" + f.id;
    }

    static String plateBreak(Force f, int k) {
        return "plate_break_" + f.id + "_" + k;
    }

    static final int GAZE_EVENT = 82, DARK_EVENT = 86, PLATE_EVENT = 104;

    // ---- sounds (exile_frontier:boss.hollow_star.<name>; vanilla stand-ins until its own are recorded) ----

    static final String S_TURN = "boss.hollow_star.turn", S_LANCE = "boss.hollow_star.lance_draw",
            S_STAR_FREE = "boss.hollow_star.star_free", S_LATCH = "boss.hollow_star.latch",
            S_OPENING = "boss.hollow_star.opening", S_DEATH = "boss.hollow_star.death";
    /** The rest of its table (docs/bosses/20-hollow-star.md, Sound; #3200). */
    static final String S_TURN_TELL = "boss.hollow_star.turn_tell", S_NULL_CLINK = "boss.hollow_star.null_clink",
            S_PLATE_BREAK = "boss.hollow_star.plate_break", S_STAR_HOME = "boss.hollow_star.star_home",
            S_INHALE = "boss.hollow_star.inhale", S_KILN_ROAR = "boss.hollow_star.kiln_roar",
            S_GLOB_SPIT = "boss.hollow_star.glob_spit", S_ARC_CHARGE = "boss.hollow_star.arc_charge",
            S_SPIRE_WHISTLE = "boss.hollow_star.spire_whistle", S_GLARE_SWELL = "boss.hollow_star.glare_swell",
            S_LENS_FOCUS = "boss.hollow_star.lens_focus", S_FLYWHEEL = "boss.hollow_star.flywheel",
            S_RECALL = "boss.hollow_star.recall", S_CRACKING = "boss.hollow_star.cracking",
            S_FACE_FALL = "boss.hollow_star.face_fall", S_LIGHT_INHALE = "boss.hollow_star.light_inhale",
            S_HEART_PULSE = "boss.hollow_star.heart_pulse", S_SKY_FILLS = "boss.hollow_star.sky_fills",
            S_MOTE_DRIFT = "mob.hollow_mote.drift", S_MOTE_DRINK = "mob.hollow_mote.drink";

    // ---- particles (boss_particles/hollow_star.json) ----

    static final String P_MOTE = "draw_mote", P_SHARD = "nullium_shard", P_GLINT = "star_glint",
            P_SPARK = "seam_spark", P_MOLTEN = "molten_drip", P_ARC = "arc_spark";
    static final DustParticleOptions DUST = new DustParticleOptions(new Vector3f(0.12F, 0.11F, 0.16F), 1.6F);
    static final DustParticleOptions STAR = new DustParticleOptions(new Vector3f(0.85F, 0.9F, 1.0F), 1.4F);
    private static final Map<String, ParticleOptions> FX = new ConcurrentHashMap<>();

    /** Its own particle {@code name}, or its dust until the set ships. */
    static ParticleOptions fx(String name) {
        return FX.computeIfAbsent(name, n -> {
            try {
                return BossParticles.of(MODEL).get(n);
            } catch (IllegalStateException missing) {
                return n.equals(P_MOTE) || n.equals(P_SHARD) ? DUST : STAR;
            }
        });
    }

    // ---- controllers ----

    private static String anim(String clip) {
        return "animation." + MODEL + "." + clip;
    }

    private static final RawAnimation LOOP_IDLE = RawAnimation.begin().thenLoop(anim(IDLE));

    /** Its idle on the "move" controller, and one action clip at a time by entity event, with no blend. */
    static void register(HollowStarEntity star, AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(star, "move", 5, state -> state.setAndContinue(LOOP_IDLE)));
        AnimationController<HollowStarEntity> action = new AnimationController<>(star, "action", 0, state -> PlayState.STOP);
        for (Act act : Act.values()) {
            action.triggerableAnim(act.clip, act.holds()
                    ? RawAnimation.begin().thenPlayAndHold(anim(act.clip)) : RawAnimation.begin().thenPlay(anim(act.clip)));
        }
        for (int n = 0; n < 4; n++) action.triggerableAnim(gaze(n), RawAnimation.begin().thenPlayAndHold(anim(gaze(n))));
        for (Force f : Force.values()) {
            action.triggerableAnim(dark(f), RawAnimation.begin().thenPlay(anim(dark(f))));
            for (int k = 0; k < PLATES; k++) {
                action.triggerableAnim(plateBreak(f, k), RawAnimation.begin().thenPlay(anim(plateBreak(f, k))));
            }
        }
        action.triggerableAnim(DEATH, RawAnimation.begin().thenPlayAndHold(anim(DEATH)));
        controllers.add(BossFx.on(action)); // motes, shards, glints, sparks: boss_drafts/hollow_star.effects.json
    }

    /** Client: plays the clip entity event {@code id} names. True when the event was one of its own. */
    static boolean play(HollowStarEntity star, byte id) {
        String clip = clip(id);
        if (clip != null) {
            star.triggerAnim("action", clip);
            return true;
        }
        if (id == EntityEvent.DEATH) star.triggerAnim("action", DEATH);
        return false;
    }

    private static String clip(byte id) {
        for (Act act : Act.values()) if (id == act.event) return act.clip;
        if (id >= GAZE_EVENT && id < GAZE_EVENT + 4) return gaze(id - GAZE_EVENT);
        if (id >= DARK_EVENT && id < DARK_EVENT + 4) return dark(Force.values()[id - DARK_EVENT]);
        int plate = id - PLATE_EVENT;
        if (plate >= 0 && plate < 4 * PLATES) return plateBreak(Force.values()[plate / PLATES], plate % PLATES);
        return null;
    }

    static byte plateEvent(Force f, int k) {
        return (byte) (PLATE_EVENT + f.ordinal() * PLATES + k);
    }
}

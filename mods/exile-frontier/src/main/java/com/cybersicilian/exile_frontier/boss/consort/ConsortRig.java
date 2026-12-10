package com.cybersicilian.exile_frontier.boss.consort;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.BossFx;
import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import com.cybersicilian.exile_frontier.boss.parts.WorldClockController;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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
 * The Gleam Consort's rig in one place (docs/bosses/12-gleam-consort.md § Model, § Animations): its bone, clip, sound
 * and particle names as its model ({@code tools/textures/boss_drafts/gleam_consort*}), the client and the data ship
 * them, so a rename is one edit here; its monster parts ({@link #PARTS}); and its GeckoLib controllers.
 *
 * <p>Its parts: the gel takes blows as its body; the eight veil plates turn them (×{@link #PLATE_HIT}) and crack blue,
 * and one cracked through falls away and bares the gel under it (×{@link #GEL_BARE}); the two front doors are the
 * cradle's face, and hits there count ×{@link #DOOR_HIT} (the plan's "front hits count double"); the tall centre spike
 * of its crown breaks off whole, chipping amethyst, and with it gone its lance fires from the core alone.
 */
final class ConsortRig {
    private ConsortRig() {
    }

    /** The model, {@code geo/entity/gleam_consort.geo.json}, and the scale its renderer draws it at. */
    static final String MODEL = "gleam_consort";
    static final float SCALE = 1.0F;

    // ---- bones ----
    static final String BODY = "body", GEL = "gel", CORE = "core", MOUTH = "mouth", VEIL = "veil", SPIKES = "spikes";
    static final String DOOR_L = "door_l", DOOR_R = "door_r", PLATE_L = "plate_l", PLATE_R = "plate_r",
            PLATE_BACK = "plate_back", SPIKE_C = "spike_c";
    /** The four top plates, split by the glowing cross crack. */
    static final List<String> TOP = List.of("plate_ne", "plate_nw", "plate_se", "plate_sw");

    // ---- clips (animation.gleam_consort.<clip>) ----
    static final String IDLE = "idle", GLIDE = "glide", SUMMON = "summon", DEATH = "death";
    static final String FAN_CHARGE = "fan_charge", FAN_RELEASE = "fan_release", RISE = "rise", PLUNGE_DROP = "plunge_drop",
            LAND = "land", SWALLOW_TELL = "swallow_tell", GULP = "gulp", SHATTER = "shatter", SPIT = "spit",
            BLINK_OUT = "blink_out", BLINK_IN = "blink_in", LANCE_CHARGE = "lance_charge", SPLIT = "split",
            VEIL_OPEN = "veil";
    /** Held poses the body keeps while its state lasts. */
    static final String BURDENED = "burdened", LANCE = "lance";
    /** The finisher, Digested: the swallow's tell and gulp run faster, then the hold closes. */
    static final String DIGEST = "digest";
    /** A plate broken or a heavy blow: it jolts back and wobbles. */
    static final String STAGGER = "stagger";

    // ---- timings, ticks (the choreography keys the same beats: gleam_consort_moves.py) ----
    static final int SUMMON_TICKS = 60, FAN_TELL = 25, FAN_LOCK = 15, RISE_TICKS = 20, DROP_TICKS = 6,
            SWALLOW_TELL_TICKS = 30, BLINK_TELL = 20, LANCE_TELL = 35, VEIL_TICKS = 160, DEATH_TICKS = 60;
    /** Ticks into the digest clip the doors slam on the held player (the finisher's seize). */
    static final int DIGEST_IMPACT = 14;

    // ---- zones ----
    static final String GEL_ZONE = "gel";
    /** The plates turn blows; a plate shattered off bares the gel under it. The doors take the cradle's double hits. */
    static final float PLATE_HIT = 0.5F, PLATE_SHARE = 0.08F, GEL_BARE = 1.25F, DOOR_HIT = 2.0F, DOOR_SHARE = 0.06F,
            SPIKE_HIT = 0.75F, SPIKE_SHARE = 0.05F;
    /** Every zone that cracks by its own hits and breaks off (bosses.py CRACKS names the same). */
    static final List<String> BREAKS = List.of(DOOR_L, DOOR_R, PLATE_L, PLATE_R, PLATE_BACK, "plate_ne", "plate_nw",
            "plate_se", "plate_sw", SPIKE_C);

    static final BossParts.Spec PARTS = parts();

    private static BossParts.Spec parts() {
        List<BossParts.Hitbox> boxes = new java.util.ArrayList<>();
        List<BossParts.Zone> zones = new java.util.ArrayList<>();
        boxes.add(BossParts.Hitbox.of(GEL, GEL_ZONE));
        zones.add(BossParts.Zone.breaks(GEL_ZONE, 1.0F, 0.0F, 1.0F).chips(Blocks.PURPLE_STAINED_GLASS.defaultBlockState()));
        for (String part : BREAKS) {
            boxes.add(BossParts.Hitbox.of(part));
            zones.add(zone(part));
        }
        return new BossParts.Spec(ExileFrontier.id(MODEL), SCALE, List.copyOf(boxes), List.copyOf(zones),
                Blocks.CALCITE.defaultBlockState(), SoundEvents.AMETHYST_BLOCK_HIT, SoundEvents.GLASS_BREAK);
    }

    private static BossParts.Zone zone(String part) {
        if (part.equals(SPIKE_C)) {
            return BossParts.Zone.breaks(SPIKE_C, SPIKE_HIT, SPIKE_SHARE, 0.0F).chips(Blocks.AMETHYST_BLOCK.defaultBlockState());
        }
        if (part.startsWith("door")) return BossParts.Zone.breaks(part, DOOR_HIT, DOOR_SHARE, DOOR_HIT);
        return BossParts.Zone.breaks(part, PLATE_HIT, PLATE_SHARE, GEL_BARE);
    }

    /**
     * What the clients play by entity event, each a clip of the same name on its "action" controller (the plan's
     * events 70 to 82; its rise out of the bed 83, its veil 84, a stagger 85; death on vanilla's).
     */
    enum Act {
        FAN_CHARGE(ConsortRig.FAN_CHARGE, 70), FAN_RELEASE(ConsortRig.FAN_RELEASE, 71), RISE(ConsortRig.RISE, 72),
        PLUNGE_DROP(ConsortRig.PLUNGE_DROP, 73), LAND(ConsortRig.LAND, 74), SWALLOW_TELL(ConsortRig.SWALLOW_TELL, 75),
        GULP(ConsortRig.GULP, 76), SHATTER(ConsortRig.SHATTER, 77), SPIT(ConsortRig.SPIT, 78),
        BLINK_OUT(ConsortRig.BLINK_OUT, 79), BLINK_IN(ConsortRig.BLINK_IN, 80), LANCE_CHARGE(ConsortRig.LANCE_CHARGE, 81),
        SPLIT(ConsortRig.SPLIT, 82), SUMMON(ConsortRig.SUMMON, 83), VEIL(ConsortRig.VEIL_OPEN, 84),
        STAGGER(ConsortRig.STAGGER, 85);

        final String clip;
        final byte event;

        Act(String clip, int event) {
            this.clip = clip;
            this.event = (byte) event;
        }
    }

    // ---- sounds (exile_frontier:entity.gleam_consort.<name>, docs/bosses/12-gleam-consort.md § Sound) ----

    /** Plays {@code exile_frontier:entity.gleam_consort.<name>} at {@code at}. */
    static void sound(Level level, Vec3 at, String name, float volume, float pitch) {
        ResourceLocation id = ExileFrontier.id("entity." + MODEL + "." + name);
        SoundEvent sound = BuiltInRegistries.SOUND_EVENT.get(id);
        level.playSound(null, at.x, at.y, at.z, sound != null ? sound : SoundEvent.createVariableRangeEvent(id),
                SoundSource.HOSTILE, volume, pitch);
    }

    static final String S_CHIME_CHARGE = "chime_charge", S_CHIME_LOCK = "chime_lock", S_SHARD_FIRE = "shard_fire",
            S_BLINK_OUT = "blink_out", S_BLINK_IN = "blink_in", S_PLUNGE_RISE = "plunge_rise",
            S_PLUNGE_LAND = "plunge_land", S_VEIL = "veil", S_DEATH = "death";

    // ---- particles (boss_particles/gleam_consort.json) ----

    static final String P_MOTE = "gleam_mote", P_DROP = "glaze_drop", P_GLINT = "shard_glint", P_STAR = "star_trail",
            P_CHIP = "enamel_chip", P_CHIME = "chime_ring";
    /** Tells drawn on the floor: the white of a ring that follows, the violet it locks to. */
    static final DustParticleOptions WHITE = new DustParticleOptions(new Vector3f(0.93F, 0.95F, 1.0F), 1.6F);
    static final DustParticleOptions VIOLET = new DustParticleOptions(new Vector3f(0.55F, 0.36F, 0.86F), 1.6F);
    private static final Map<String, ParticleOptions> FX = new ConcurrentHashMap<>();

    /** Its own particle {@code name}; its tell dust until its set ships, never a crash mid-fight. */
    static ParticleOptions fx(String name) {
        return FX.computeIfAbsent(name, n -> {
            try {
                return BossParticles.of(MODEL).get(n);
            } catch (IllegalStateException missing) {
                return n.equals(P_DROP) ? VIOLET : WHITE;
            }
        });
    }

    // ---- controllers ----

    private static String anim(String clip) {
        return "animation." + MODEL + "." + clip;
    }

    private static final RawAnimation LOOP_IDLE = RawAnimation.begin().thenLoop(anim(IDLE));
    private static final RawAnimation LOOP_GLIDE = RawAnimation.begin().thenLoop(anim(GLIDE));
    private static final RawAnimation LOOP_BURDENED = RawAnimation.begin().thenLoop(anim(BURDENED));
    private static final RawAnimation LOOP_LANCE = RawAnimation.begin().thenLoop(anim(LANCE));

    /**
     * Its controllers: its state's loop on the world clock (drifting, gliding, burdened with a captive, locked in its
     * lance); one "action" clip at a time by entity event, with no blend, so frame t shows t after its cue, when the
     * server lands the blow; the finisher's clips on the same controller.
     */
    static void register(GleamConsortEntity consort, AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new WorldClockController<>(consort, "move", 5, state -> state.setAndContinue(switch (consort.state()) {
            case BURDENED -> LOOP_BURDENED;
            case LANCE -> LOOP_LANCE;
            case DRIFT -> state.isMoving() && !consort.revealing() ? LOOP_GLIDE : LOOP_IDLE;
        })));
        AnimationController<GleamConsortEntity> action = new AnimationController<>(consort, "action", 0, state -> PlayState.STOP);
        for (Act act : Act.values()) action.triggerableAnim(act.clip, RawAnimation.begin().thenPlay(anim(act.clip)));
        action.triggerableAnim(DIGEST, RawAnimation.begin().thenPlay(anim(DIGEST)));
        action.triggerableAnim(DEATH, RawAnimation.begin().thenPlayAndHold(anim(DEATH)));
        controllers.add(BossFx.on(action)); // motes, glints, drops, chimes: boss_drafts/gleam_consort.effects.json
    }

    /** Client: plays the clip entity event {@code id} names. True when the event was one of its acts. */
    static boolean play(GleamConsortEntity consort, byte id) {
        for (Act act : Act.values()) {
            if (id == act.event) {
                consort.triggerAnim("action", act.clip);
                return true;
            }
        }
        if (id == EntityEvent.DEATH) consort.triggerAnim("action", DEATH);
        return false;
    }
}

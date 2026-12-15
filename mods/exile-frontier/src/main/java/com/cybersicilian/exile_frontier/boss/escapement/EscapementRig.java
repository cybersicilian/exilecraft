package com.cybersicilian.exile_frontier.boss.escapement;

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
 * The Escapement's rig (docs/bosses/16-escapement.md § Model, § Animations; #3103): its bones, clips and timings (the
 * choreography keys the same beats: tools/textures/boss_drafts/escapement_moves.py), its part hitboxes and zones, its
 * sounds and particles, and its controllers.
 */
final class EscapementRig {
    private EscapementRig() {
    }

    /** The model, {@code geo/entity/escapement.geo.json}, and the scale its renderer draws it at. */
    static final String MODEL = "escapement";
    static final float SCALE = 1.0F;

    // ---- bones ----
    static final String TRUNK = "trunk", HOOD = "hood", WHEEL = "escape_wheel", PENDULUM = "pendulum",
            LEFT_FOREARM = "left_forearm", RIGHT_FOREARM = "right_forearm", LEFT_ANCHOR = "left_anchor",
            RIGHT_ANCHOR = "right_anchor", LEFT_SHIN = "left_shin", RIGHT_SHIN = "right_shin";
    /** Its twelve wheel teeth, {@code tooth_0} at 12 o'clock and on clockwise; a thrown one hides (the TEETH mask). */
    static final int TEETH = 12;

    static String tooth(int i) {
        return "tooth_" + i;
    }

    // ---- clips (animation.escapement.<clip>) ----
    static final String IDLE = "idle", WALK = "walk", SUMMON = "summon", DEATH = "death";
    static final String PALLET_STRIKE = "pallet_strike", TOOTH_FAN = "tooth_fan", WINDING_STEP = "winding_step",
            LOCK_WINDUP = "lock_windup", LOCK_CLUNK = "lock_clunk", LOCK_RELEASE = "lock_release",
            SET_STRIKE = "set_strike", MOUNT_ARBOR = "mount_arbor", TOOTH_RAIN = "tooth_rain",
            STRIKING_HOUR = "striking_hour", SPLIT_SECOND = "split_second", STAGGER = "stagger";
    /** Stopped, the finisher: the seize and the kill. */
    static final String STOP = "stop", SWING_THROUGH = "swing_through";

    // ---- timings, ticks ----
    static final int SUMMON_TICKS = 80, PALLET_TELL = 24, PALLET_SLAM = 8, PALLET_STUCK = 12, FAN_TELL = 30,
            STEP_TELL = 30, STEP_RUN = 10, LOCK_TELL = 40, DEATH_TICKS = 100;
    /** Ticks into the finisher's clips the lock clunks shut on the player, and the pendulum swings through them. */
    static final int STOP_IMPACT = 10, SWING_IMPACT = 12;

    // ---- zones ----
    static final String BODY_ZONE = "body";
    /** The arms take blows square (the plan's free hit on a stuck forearm); the hood is its weak point. */
    static final float ARM_HIT = 1.0F, ARM_SHARE = 0.08F, HOOD_HIT = 1.4F, HOOD_SHARE = 0.06F, WHEEL_HIT = 1.2F,
            WHEEL_SHARE = 0.06F, SHIN_HIT = 1.0F, SHIN_SHARE = 0.07F;
    /** How much slower a lost shin leaves it (Limbs, summed). */
    static final float LEG_SLOW = 0.35F;

    static final BossParts.Spec PARTS = new BossParts.Spec(ExileFrontier.id(MODEL), SCALE,
            List.of(BossParts.Hitbox.of(TRUNK, BODY_ZONE), BossParts.Hitbox.of(HOOD), BossParts.Hitbox.of(WHEEL),
                    BossParts.Hitbox.of(LEFT_FOREARM), BossParts.Hitbox.of(RIGHT_FOREARM), BossParts.Hitbox.of(LEFT_SHIN),
                    BossParts.Hitbox.of(RIGHT_SHIN)),
            List.of(BossParts.Zone.breaks(BODY_ZONE, 1.0F, 0.0F, 1.0F),
                    BossParts.Zone.breaks(HOOD, HOOD_HIT, HOOD_SHARE, HOOD_HIT).chips(Blocks.GOLD_BLOCK.defaultBlockState()),
                    BossParts.Zone.breaks(WHEEL, WHEEL_HIT, WHEEL_SHARE, 1.0F).chips(Blocks.GOLD_BLOCK.defaultBlockState()),
                    BossParts.Zone.breaks(LEFT_FOREARM, ARM_HIT, ARM_SHARE, 0.0F).chips(Blocks.REDSTONE_BLOCK.defaultBlockState()),
                    BossParts.Zone.breaks(RIGHT_FOREARM, ARM_HIT, ARM_SHARE, 0.0F).chips(Blocks.REDSTONE_BLOCK.defaultBlockState()),
                    BossParts.Zone.breaks(LEFT_SHIN, SHIN_HIT, SHIN_SHARE, 0.0F).chips(Blocks.GOLD_BLOCK.defaultBlockState()),
                    BossParts.Zone.breaks(RIGHT_SHIN, SHIN_HIT, SHIN_SHARE, 0.0F).chips(Blocks.GOLD_BLOCK.defaultBlockState())),
            Blocks.GOLD_BLOCK.defaultBlockState(), SoundEvents.ANVIL_LAND, SoundEvents.CHAIN_BREAK);

    /**
     * What losing a limb costs it (Limbs): the right anchor makes the pallet strike, so losing it ends that; the tooth
     * fan sweeps with the left, so losing it ends the fan. A shin broken at the knee brings it to that knee (Kneel,
     * #2093): it hobbles and crutches on an anchor, and the winding step's lunge, a standing body's move, is gone.
     */
    static final Limbs LIMBS = Limbs.declare(PARTS.model(), Limbs.builder()
            .arm("right_forearm", PALLET_STRIKE) // literals: boss_checks reads the zones off these calls
            .arm("left_forearm", TOOTH_FAN)
            .kneels(LEG_SLOW, "left_shin", "right_shin", WINDING_STEP)
            .build());

    /** What the clients play by entity event: the plan's events 70 to 80, its climb out of the shaft 81, a stagger 82, its strike from a knee 83. */
    enum Act {
        PALLET_STRIKE(EscapementRig.PALLET_STRIKE, 70), TOOTH_FAN(EscapementRig.TOOTH_FAN, 71),
        WINDING_STEP(EscapementRig.WINDING_STEP, 72), LOCK_WINDUP(EscapementRig.LOCK_WINDUP, 73),
        LOCK_CLUNK(EscapementRig.LOCK_CLUNK, 74), LOCK_RELEASE(EscapementRig.LOCK_RELEASE, 75),
        SET_STRIKE(EscapementRig.SET_STRIKE, 76), MOUNT_ARBOR(EscapementRig.MOUNT_ARBOR, 77),
        TOOTH_RAIN(EscapementRig.TOOTH_RAIN, 78), STRIKING_HOUR(EscapementRig.STRIKING_HOUR, 79),
        SPLIT_SECOND(EscapementRig.SPLIT_SECOND, 80), SUMMON(EscapementRig.SUMMON, 81), STAGGER(EscapementRig.STAGGER, 82),
        KNEEL_STRIKE(Kneel.STRIKE, 83);

        final String clip;
        final byte event;

        Act(String clip, int event) {
            this.clip = clip;
            this.event = (byte) event;
        }
    }

    // ---- sounds (exile_frontier:entity.escapement.<name>, docs/bosses/16-escapement.md § Sound) ----

    static final String S_TICK = "tick", S_TOCK = "tock", S_LOCK = "lock", S_PALLET_RAISE = "pallet_raise",
            S_PALLET_SLAM = "pallet_slam", S_TOOTH_WHIR = "tooth_whir", S_WINDING = "winding", S_DEATH = "death";
    /** Slice 2's (#3144): the release, a laid piece's chime, the rings, the snap, the hands, the hour, the Winders. */
    static final String S_RELEASE = "release", S_SET_CHIME = "set_chime", S_RING_TURN = "ring_turn",
            S_MAINSPRING_SNAP = "mainspring_snap", S_HAND_SWEEP = "hand_sweep", S_STRIKE_HOUR = "strike_hour",
            S_WINDER_SKITTER = "winder_skitter", S_WINDER_WIND = "winder_wind", S_STOPPED = "stopped";

    /** Plays {@code exile_frontier:entity.escapement.<name>} at {@code at}. */
    static void sound(Level level, Vec3 at, String name, float volume, float pitch) {
        ResourceLocation id = ExileFrontier.id("entity." + MODEL + "." + name);
        SoundEvent sound = BuiltInRegistries.SOUND_EVENT.get(id);
        level.playSound(null, at.x, at.y, at.z, sound != null ? sound : SoundEvent.createVariableRangeEvent(id),
                SoundSource.HOSTILE, volume, pitch);
    }

    // ---- particles (boss_particles/escapement.json) ----

    static final String P_DUST = "brass_dust", P_SPARK = "pallet_spark", P_TRACE = "amber_trace", P_RING = "stopped_ring";
    /** Tells drawn on the floor: the brass of a strip or a line. */
    static final DustParticleOptions BRASS = new DustParticleOptions(new Vector3f(0.85F, 0.66F, 0.28F), 1.6F);
    private static final Map<String, ParticleOptions> FX = new ConcurrentHashMap<>();

    /** Its own particle {@code name}; its tell dust until its set ships, never a crash mid-fight. */
    static ParticleOptions fx(String name) {
        return FX.computeIfAbsent(name, n -> {
            try {
                return BossParticles.of(MODEL).get(n);
            } catch (IllegalStateException missing) {
                return BRASS;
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
     * Its controllers: idle or walk on the world clock (or its brace and crutch on a knee), standing still (speed 0)
     * while it is frozen in a lock, so its pendulum stops dead where it was; one "action" clip at a time by entity
     * event, with no blend; and its legs' own, kneeling and hobbling once a shin is lost.
     */
    static void register(EscapementEntity clock, AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new WorldClockController<>(clock, "move", 5, state -> {
            state.getController().setAnimationSpeed(clock.frozen() ? 0.0 : 1.0);
            // On a knee its arms brace and crutch on an anchor (Kneel.base, Gait).
            return state.setAndContinue(Gait.base(clock, MODEL, state, LOOP_IDLE, clock.revealing() ? LOOP_IDLE : LOOP_WALK));
        }));
        AnimationController<EscapementEntity> action = new AnimationController<>(clock, "action", 0, state -> PlayState.STOP);
        for (Act act : Act.values()) action.triggerableAnim(act.clip, RawAnimation.begin().thenPlay(anim(act.clip)));
        action.triggerableAnim(STOP, RawAnimation.begin().thenPlay(anim(STOP)));
        action.triggerableAnim(SWING_THROUGH, RawAnimation.begin().thenPlay(anim(SWING_THROUGH)));
        action.triggerableAnim(DEATH, RawAnimation.begin().thenPlayAndHold(anim(DEATH)));
        controllers.add(BossFx.on(action)); // dust, sparks, traces, clunks: boss_drafts/escapement.effects.json
        // Last, so its legs win: down on the knee of a lost shin whatever its arms do (Kneel, #2093).
        controllers.add(Kneel.controller(clock, MODEL));
    }

    /** Client: plays the clip entity event {@code id} names. True when the event was one of its acts. */
    static boolean play(EscapementEntity clock, byte id) {
        for (Act act : Act.values()) {
            if (id == act.event) {
                clock.triggerAnim("action", act.clip);
                return true;
            }
        }
        if (id == EntityEvent.DEATH) clock.triggerAnim("action", DEATH);
        return false;
    }
}

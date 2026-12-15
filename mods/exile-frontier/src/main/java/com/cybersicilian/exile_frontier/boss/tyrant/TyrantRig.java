package com.cybersicilian.exile_frontier.boss.tyrant;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.BossFx;
import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import com.cybersicilian.exile_frontier.boss.parts.Limbs;
import com.cybersicilian.exile_frontier.boss.parts.WorldClockController;
import java.util.ArrayList;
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
 * The Arc Tyrant's rig (docs/bosses/18-arc-tyrant.md § Model and § Animations, #3105): its bones, clips, part zones,
 * limbs, sounds and particles, and the controllers that play them. The model ({@code geo/entity/arc_tyrant.geo.json})
 * is a copper coil-chested tyrant with porcelain insulators at its joints, prong claws and a crown of eight lamps, its
 * body the rig's root and a tail of lightning hanging from it ({@code boss_drafts/arc_tyrant_rig.py}); its clips are
 * {@code arc_tyrant_moves.py}'s. The crown's spin is not in any clip: the client turns it at the synced spin rate.
 */
final class TyrantRig {
    private TyrantRig() {
    }

    static final String MODEL = "arc_tyrant";
    static final float SCALE = 1.0F;

    // ---- bones ----
    static final String CHEST = "chest", HEAD = "head", CROWN = "crown", COIL = "coil", LEFT_FOREARM = "left_forearm",
            RIGHT_FOREARM = "right_forearm", TAIL = "tail_1";
    static final int SEGMENTS = 8;

    static String segment(int i) {
        return "crown_seg_" + i;
    }

    // ---- clips (animation.arc_tyrant.<clip>) ----
    static final String IDLE = "idle", EARTHED_IDLE = "earthed_idle", SUMMON = "summon", DEATH = "death";
    /** Riding the arc: hidden by the GeoModel while the line carries it; the leap's last pose landfall picks up. */
    static final String RIDE = "ride";
    static final String LEADER = "leader", LANDFALL = "landfall", EARTHED_FALL = "earthed_fall", SWAT = "swat",
            RECOIL = "recoil", LASH = "lash", TRIP = "trip", CHARGED_AIR = "charged_air", CROWN_CHARGE = "crown_charge",
            GRAND_FALL = "grand_fall", GROUND_FAULT = "ground_fault", STAGGER = "stagger";
    /** Earthed, the finisher: the player lifted as its lightning rod, and the stroke through them. */
    static final String LIFT = "lift", ROD_STROKE = "rod_stroke";

    // ---- timings, ticks (the clips key the same beats) ----
    static final int SUMMON_TICKS = 60, LEADER_TICKS = 40, STROKE = 6, EARTHED_FALL_TICKS = 20, SWAT_TELL = 15,
            RECOIL_TELL = 20, LASH_TELL = 25, LASH_RUN = 6, DEATH_TICKS = 80;
    /** Ticks into the finisher's clips the claws close on the player and the stroke comes down. */
    static final int LIFT_IMPACT = 12, STROKE_IMPACT = 20;

    // ---- crown spin, degrees a tick (the plan's: 2 at rest, three turns in a leader) ----
    static final byte SPIN_REST = 2, SPIN_LEADER = 27, SPIN_NONE = 0;

    // ---- zones ----
    static final String BODY_ZONE = "body";
    /** The coil is its weak spot; the arms take blows square; a crown segment cracks off in a few hits. */
    static final float COIL_HIT = 1.3F, COIL_SHARE = 0.08F, ARM_HIT = 1.0F, ARM_SHARE = 0.07F, SEG_HIT = 1.2F,
            SEG_SHARE = 0.02F;

    static final BossParts.Spec PARTS = parts();

    private static BossParts.Spec parts() {
        List<BossParts.Hitbox> boxes = new ArrayList<>(List.of(BossParts.Hitbox.of(CHEST, BODY_ZONE),
                BossParts.Hitbox.of(HEAD, BODY_ZONE), BossParts.Hitbox.of(COIL), BossParts.Hitbox.of(LEFT_FOREARM),
                BossParts.Hitbox.of(RIGHT_FOREARM), BossParts.Hitbox.of(TAIL, BODY_ZONE)));
        List<BossParts.Zone> zones = new ArrayList<>(List.of(BossParts.Zone.breaks(BODY_ZONE, 1.0F, 0.0F, 1.0F),
                BossParts.Zone.breaks(COIL, COIL_HIT, COIL_SHARE, COIL_HIT).chips(Blocks.COPPER_BLOCK.defaultBlockState()),
                BossParts.Zone.breaks(LEFT_FOREARM, ARM_HIT, ARM_SHARE, 0.0F).chips(Blocks.COPPER_BLOCK.defaultBlockState()),
                BossParts.Zone.breaks(RIGHT_FOREARM, ARM_HIT, ARM_SHARE, 0.0F).chips(Blocks.COPPER_BLOCK.defaultBlockState())));
        for (int i = 0; i < SEGMENTS; i++) {
            boxes.add(BossParts.Hitbox.of(segment(i)));
            zones.add(BossParts.Zone.breaks(segment(i), SEG_HIT, SEG_SHARE, 0.0F).chips(Blocks.COPPER_BULB.defaultBlockState()));
        }
        return new BossParts.Spec(ExileFrontier.id(MODEL), SCALE, List.copyOf(boxes), List.copyOf(zones),
                Blocks.COPPER_BLOCK.defaultBlockState(), SoundEvents.COPPER_HIT, SoundEvents.COPPER_BREAK);
    }

    /**
     * What losing a claw costs it (Limbs): either claw swats and either can lash alone, so each ends only with both
     * (a move made by several limbs is gone once all of them are); the trip points with the left alone.
     */
    static final Limbs LIMBS = Limbs.declare(PARTS.model(), Limbs.builder()
            .arm("right_forearm", SWAT, LASH) // literals: boss_checks reads the zones off these calls
            .arm("left_forearm", SWAT, LASH, TRIP)
            .build());

    /** What the clients play by entity event: the plan's events 70 to 79, its ride 80, its stagger 81, its summon 82. */
    enum Act {
        LEADER(TyrantRig.LEADER, 70), LANDFALL(TyrantRig.LANDFALL, 71), EARTHED_FALL(TyrantRig.EARTHED_FALL, 72),
        SWAT(TyrantRig.SWAT, 73), RECOIL(TyrantRig.RECOIL, 74), LASH(TyrantRig.LASH, 75), TRIP(TyrantRig.TRIP, 76),
        CHARGED_AIR(TyrantRig.CHARGED_AIR, 77), GRAND_FALL(TyrantRig.GRAND_FALL, 78),
        GROUND_FAULT(TyrantRig.GROUND_FAULT, 79), RIDE(TyrantRig.RIDE, 80), STAGGER(TyrantRig.STAGGER, 81), SUMMON(TyrantRig.SUMMON, 82),
        CROWN_CHARGE(TyrantRig.CROWN_CHARGE, 83);

        final String clip;
        final byte event;

        Act(String clip, int event) {
            this.clip = clip;
            this.event = (byte) event;
        }
    }

    // ---- sounds (exile_frontier:entity.arc_tyrant.<name>, docs/bosses/18-arc-tyrant.md § Sound) ----

    static final String S_LEADER = "leader_hiss", S_STROKE = "stroke", S_SWAT = "swat_crack", S_RECOIL = "recoil_whine",
            S_BUSBAR = "busbar_hum", S_HUNTED = "hunted", S_DEATH = "death";
    /** Slice 2 (#3146): the breakers, the spokes, the water, Backfeed and the Crown Charge. */
    static final String S_BREAKER_THROW = "breaker_throw", S_BREAKER_RETURN = "breaker_return",
            S_BREAKER_CLICK = "breaker_click", S_SPOKE_RISE = "spoke_rise", S_WATER_FIZZ = "water_fizz",
            S_BACKFEED = "backfeed_whine", S_CROWN_RING = "crown_ring", S_TRIP = "trip_crackle",
            S_GRAND_EARTH = "grand_earth", S_DISCHARGE = "crown_discharge", S_CHARGE_BUZZ = "charge_buzz";
    /** The leftovers (#3453): a wire burning through, Dissonant's ground fault, the sky going black. */
    static final String S_WIRE_BURN = "wire_burn", S_FAULT = "ground_fault", S_SKY = "sky_black";

    /** Plays {@code exile_frontier:entity.arc_tyrant.<name>} at {@code at}. */
    static void sound(Level level, Vec3 at, String name, float volume, float pitch) {
        ResourceLocation id = ExileFrontier.id("entity." + MODEL + "." + name);
        SoundEvent sound = BuiltInRegistries.SOUND_EVENT.get(id);
        level.playSound(null, at.x, at.y, at.z, sound != null ? sound : SoundEvent.createVariableRangeEvent(id),
                SoundSource.HOSTILE, volume, pitch);
    }

    // ---- particles (boss_particles/arc_tyrant.json) ----

    static final String P_SPARK = "arc_spark", P_MOTE = "static_mote", P_FLARE = "crown_flare";
    /** Tells drawn on the floor and in the air: the blue-white of a leader, a lane, a ring. */
    static final DustParticleOptions ARC = new DustParticleOptions(new Vector3f(0.72F, 0.86F, 1.0F), 1.4F);
    private static final Map<String, ParticleOptions> FX = new ConcurrentHashMap<>();

    /** Its own particle {@code name}; its tell dust until its set ships, never a crash mid-fight. */
    static ParticleOptions fx(String name) {
        return FX.computeIfAbsent(name, n -> {
            try {
                return BossParticles.of(MODEL).get(n);
            } catch (IllegalStateException missing) {
                return ARC;
            }
        });
    }

    // ---- controllers ----

    private static String anim(String clip) {
        return "animation." + MODEL + "." + clip;
    }

    private static final RawAnimation LOOP_PERCH = RawAnimation.begin().thenLoop(anim(IDLE));
    private static final RawAnimation LOOP_EARTHED = RawAnimation.begin().thenLoop(anim(EARTHED_IDLE));

    /**
     * Its controllers: perched or earthed on the world clock; one "action" clip at a time by entity event, with no
     * blend. Riding an arc it is hidden (the renderer's), so no clip plays for the ride.
     */
    static void register(ArcTyrantEntity tyrant, AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new WorldClockController<>(tyrant, "move", 5,
                state -> state.setAndContinue(tyrant.earthed() ? LOOP_EARTHED : LOOP_PERCH)));
        AnimationController<ArcTyrantEntity> action = new AnimationController<>(tyrant, "action", 0, state -> PlayState.STOP);
        for (Act act : Act.values()) action.triggerableAnim(act.clip, RawAnimation.begin().thenPlay(anim(act.clip)));
        action.triggerableAnim(CROWN_CHARGE, RawAnimation.begin().thenPlay(anim(CROWN_CHARGE)));
        action.triggerableAnim(LIFT, RawAnimation.begin().thenPlay(anim(LIFT)));
        action.triggerableAnim(ROD_STROKE, RawAnimation.begin().thenPlay(anim(ROD_STROKE)));
        action.triggerableAnim(DEATH, RawAnimation.begin().thenPlayAndHold(anim(DEATH)));
        controllers.add(BossFx.on(action)); // sparks, motes, crown flares: boss_drafts/arc_tyrant.effects.json
    }

    /** Client: plays the clip entity event {@code id} names. True when the event was one of its acts. */
    static boolean play(ArcTyrantEntity tyrant, byte id) {
        for (Act act : Act.values()) {
            if (id == act.event) {
                tyrant.triggerAnim("action", act.clip);
                return true;
            }
        }
        if (id == EntityEvent.DEATH) tyrant.triggerAnim("action", DEATH);
        return false;
    }
}

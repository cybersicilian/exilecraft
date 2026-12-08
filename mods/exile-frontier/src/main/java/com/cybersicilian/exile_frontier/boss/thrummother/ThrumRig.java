package com.cybersicilian.exile_frontier.boss.thrummother;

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
 * The Thrummother's rig in one place (docs/bosses/04-thrummother.md § Model, § Animations): bone and clip names as
 * {@code tools/textures/boss_drafts/thrummother_clips.py} writes them, her monster parts ({@link #PARTS}), and her
 * controllers: move (idle, walk, or the wing blur while she flies), action.
 *
 * <p>Parts follow the abdomen chain, so a blow lands on the segment drawn where it swings, not on empty air (the plan's
 * three {@code PartEntity} boxes, done as the shared monster parts). Her glassy wings have no box (said in the
 * bestiary); the shard in her comb is a weak point that cracks off.
 */
final class ThrumRig {
    private ThrumRig() {
    }

    static final String MODEL = "thrummother";
    static final float SCALE = 1.0F;

    // ---- bones ----
    static final String THORAX = "thorax", HEAD = "head", MANTLE = "mantle", SHARD = "shard",
            ABDOMEN_1 = "abdomen_1", ABDOMEN_2 = "abdomen_2", ABDOMEN_3 = "abdomen_3", ABDOMEN_4 = "abdomen_4";
    static final List<String> GLOW = List.of("abdomen_1_glow", "abdomen_2_glow", "abdomen_3_glow", "abdomen_4_glow",
            "shard_glow", "antenna_glow_l", "antenna_glow_r");

    // ---- clips (animation.thrummother.<clip>) ----
    static final String IDLE = "idle", WALK = "walk", FLY = "fly", SUMMON = "summon", DANCE_TURN = "dance_turn",
            BUZZ = "buzz", BUZZ_FAST = "buzz_fast", LAUNCH = "launch", CHARGE_WINDUP = "charge_windup",
            CHARGE_TURN = "charge_turn", THRUM = "thrum", PIPE = "pipe", FAN = "fan", SWARMING = "swarming", DEATH = "death";
    static final int SUMMON_TICKS = 40, DEATH_TICKS = 60;

    // ---- zones ----
    static final String BODY_ZONE = "body", ABDOMEN_ZONE = "abdomen", SHARD_ZONE = "shard";
    static final float BODY_HIT = 1.0F, ABDOMEN_HIT = 1.0F, SHARD_HIT = 1.5F;

    static final BossParts.Spec PARTS = new BossParts.Spec(ExileFrontier.id(MODEL), SCALE,
            List.of(BossParts.Hitbox.of(THORAX, BODY_ZONE), BossParts.Hitbox.of(HEAD, BODY_ZONE),
                    BossParts.Hitbox.of(ABDOMEN_2, ABDOMEN_ZONE), BossParts.Hitbox.of(ABDOMEN_3, ABDOMEN_ZONE),
                    BossParts.Hitbox.of(SHARD, SHARD_ZONE)),
            List.of(BossParts.Zone.weak(BODY_ZONE, BODY_HIT), BossParts.Zone.weak(ABDOMEN_ZONE, ABDOMEN_HIT),
                    BossParts.Zone.breaks(SHARD_ZONE, SHARD_HIT, 0.1F, BODY_HIT).chips(Blocks.HONEYCOMB_BLOCK.defaultBlockState())),
            Blocks.HONEYCOMB_BLOCK.defaultBlockState(), SoundEvents.BEEHIVE_WORK, SoundEvents.BEEHIVE_SHEAR);

    /** Clips on the "action" controller by entity event (70 on, the plan's numbering). */
    enum Act {
        DANCE_TURN(ThrumRig.DANCE_TURN, 70), BUZZ(ThrumRig.BUZZ, 71), LAUNCH(ThrumRig.LAUNCH, 72),
        CHARGE_WINDUP(ThrumRig.CHARGE_WINDUP, 73), CHARGE_TURN(ThrumRig.CHARGE_TURN, 74), THRUM(ThrumRig.THRUM, 75),
        PIPE(ThrumRig.PIPE, 76), FAN(ThrumRig.FAN, 77), SWARMING(ThrumRig.SWARMING, 78), SUMMON(ThrumRig.SUMMON, 79),
        BUZZ_FAST(ThrumRig.BUZZ_FAST, 80);

        final String clip;
        final byte event;

        Act(String clip, int event) {
            this.clip = clip;
            this.event = (byte) event;
        }
    }

    // ---- sounds: vanilla stand-ins until her own (§ Sound) ----

    private static final Map<String, SoundEvent> SOUND = Map.ofEntries(
            Map.entry("turn", SoundEvents.BEE_POLLINATE), Map.entry("buzz", SoundEvents.BEE_LOOP_AGGRESSIVE),
            Map.entry("launch", SoundEvents.BEEHIVE_EXIT), Map.entry("land", SoundEvents.BEEHIVE_ENTER),
            Map.entry("charge_windup", SoundEvents.BEE_LOOP), Map.entry("charge", SoundEvents.BEE_LOOP_AGGRESSIVE),
            Map.entry("charge_turn", SoundEvents.HONEY_BLOCK_SLIDE), Map.entry("thrum_charge", SoundEvents.BEACON_AMBIENT),
            Map.entry("thrum", SoundEvents.BEACON_DEACTIVATE), Map.entry("pipe", SoundEvents.NOTE_BLOCK_FLUTE.value()),
            Map.entry("fan", SoundEvents.ELYTRA_FLYING), Map.entry("swarming", SoundEvents.BEEHIVE_DRIP),
            Map.entry("wake", SoundEvents.BEEHIVE_WORK), Map.entry("death", SoundEvents.BEE_DEATH),
            Map.entry("curtain", SoundEvents.BEE_LOOP_AGGRESSIVE), Map.entry("honey", SoundEvents.HONEY_BLOCK_SLIDE),
            Map.entry("uncap", SoundEvents.HONEYCOMB_WAX_ON), Map.entry("royal_comb_wake", SoundEvents.BEEHIVE_WORK),
            Map.entry("heat_ball", SoundEvents.FIRE_EXTINGUISH));

    static void sound(Level level, Vec3 at, String name, float volume, float pitch) {
        SoundEvent sound = SOUND.get(name);
        if (sound != null) level.playSound(null, at.x, at.y, at.z, sound, SoundSource.HOSTILE, volume, pitch);
    }

    // ---- particles (boss_particles/thrummother.json once drawn; dust until then) ----

    static final String P_SWARM = "swarm", P_WAX = "wax", P_GLINT = "glint";
    /** Tells on the floor: the gold shimmer of a landing, the wax dust of a lane, the Thrum's ring. */
    static final DustParticleOptions SHIMMER = new DustParticleOptions(new Vector3f(0.95F, 0.75F, 0.25F), 1.4F);
    /** A heat dance (#2651): her stripes, its landing and the ball glow orange. */
    static final DustParticleOptions HEAT = new DustParticleOptions(new Vector3f(1.0F, 0.42F, 0.08F), 1.3F);
    static final DustParticleOptions WAX_DUST = new DustParticleOptions(new Vector3f(0.92F, 0.85F, 0.63F), 1.5F);
    static final DustParticleOptions SPOKE = new DustParticleOptions(new Vector3f(0.81F, 0.9F, 1.0F), 1.1F);
    /** Honey on the floor (#2581), a glisten over each flooded cell. */
    static final DustParticleOptions HONEY = new DustParticleOptions(new Vector3f(0.95F, 0.62F, 0.12F), 1.6F);
    static final DustParticleOptions SWARM_DOT = new DustParticleOptions(new Vector3f(0.23F, 0.16F, 0.1F), 0.8F);
    private static final Map<String, ParticleOptions> FX = new ConcurrentHashMap<>();

    static ParticleOptions fx(String name) {
        return FX.computeIfAbsent(name, n -> {
            try {
                return BossParticles.of(MODEL).get(n);
            } catch (IllegalStateException missing) {
                return n.equals(P_WAX) ? WAX_DUST : n.equals(P_GLINT) ? SHIMMER : SWARM_DOT;
            }
        });
    }

    // ---- controllers ----

    private static String anim(String clip) {
        return "animation." + MODEL + "." + clip;
    }

    private static final RawAnimation LOOP_IDLE = RawAnimation.begin().thenLoop(anim(IDLE));
    private static final RawAnimation LOOP_WALK = RawAnimation.begin().thenLoop(anim(WALK));
    private static final RawAnimation LOOP_FLY = RawAnimation.begin().thenLoop(anim(FLY));

    static void register(ThrummotherEntity queen, AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new WorldClockController<>(queen, "move", 4, state -> state.setAndContinue(
                queen.flying() ? LOOP_FLY : state.isMoving() && !queen.revealing() ? LOOP_WALK : LOOP_IDLE)));
        AnimationController<ThrummotherEntity> action = new AnimationController<>(queen, "action", 0, state -> PlayState.STOP);
        for (Act act : Act.values()) {
            boolean hold = act == Act.CHARGE_WINDUP || act == Act.SWARMING || act == Act.SUMMON;
            action.triggerableAnim(act.clip, hold ? RawAnimation.begin().thenPlayAndHold(anim(act.clip))
                    : RawAnimation.begin().thenPlay(anim(act.clip)));
        }
        action.triggerableAnim(DEATH, RawAnimation.begin().thenPlayAndHold(anim(DEATH)));
        controllers.add(BossFx.on(action));
    }

    static boolean play(ThrummotherEntity queen, byte id) {
        for (Act act : Act.values()) {
            if (id == act.event) {
                queen.triggerAnim("action", act.clip);
                return true;
            }
        }
        if (id == EntityEvent.DEATH) queen.triggerAnim("action", DEATH);
        return false;
    }
}

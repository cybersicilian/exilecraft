package com.cybersicilian.exile_frontier.boss.selenarch;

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
 * The Selenarch's rig in one place (docs/bosses/26-selenarch.md § Model, § Animations): its bone, clip, sound and
 * particle names as the model (lane A), the client and the data ship them, so a rename is one edit here; its monster
 * parts ({@link #PARTS}); and its GeckoLib controllers.
 *
 * <p>Plates 1 to 8 turn blows aside (×{@link #PLATE_HIT}) and crack, but only a fall breaks one
 * ({@code SelenarchFall}); under a broken plate the hide takes ×{@link #HIDE_BARE}. The brow shield takes ×{@link #BROW_HIT}
 * and never breaks; the horns take ×{@link #HORN_HIT} and chip, and the left horn snaps to a stump in phase three.
 */
final class SelenarchRig {
    private SelenarchRig() {
    }

    /** The model, {@code geo/entity/selenarch.geo.json}, and the scale its renderer draws it at. */
    static final String MODEL = "selenarch";
    static final float SCALE = 1.0F;

    // ---- bones (lane A's model) ----
    static final String BODY = "body", HEAD = "head", HORN_L = "horn_l", HORN_R = "horn_r", JAW = "jaw";
    static final String HOOF_FL = "hoof_fl", HOOF_FR = "hoof_fr", HOOF_BL = "hoof_bl", HOOF_BR = "hoof_br";
    static final int PLATE_COUNT = 8;
    /** {@code plate_1} to {@code plate_8}: each bone is its own zone of the same name. */
    static final List<String> PLATES = IntStream.rangeClosed(1, PLATE_COUNT).mapToObj(i -> "plate_" + i).toList();

    // ---- clips (lane A's animation file, animation.selenarch.<clip>) ----
    static final String RISE = "rise", IDLE = "idle_braced", CHARGE_WINDUP = "charge_windup", CHARGE = "charge",
            SKID = "skid", BOUND_WINDUP = "bound_windup", BOUND = "bound", LAND = "land", HOOK = "hook", TOSS = "toss",
            FALL = "fall", FALLEN = "fallen", RETURN_WINDUP = "return_windup", DEATH = "death", HOOF_PIN = "hoof_pin",
            FLARE = "flare";
    /** Its walk between blows (the slow gallop is the charge's). */
    static final String WALK = "walk";
    /** Ticks into {@link #HOOF_PIN} the forehoof comes down (the finisher's seize). */
    static final int HOOF_PIN_IMPACT = 16;
    /** The rise clip's length: the summon holds it this long. */
    static final int RISE_TICKS = 120;

    // ---- zones ----
    static final String BROW = "brow", HIDE = "hide", LEGS = "legs";
    static final float PLATE_HIT = 0.2F, HIDE_BARE = 1.5F, BROW_HIT = 0.2F, HORN_HIT = 0.5F;
    /**
     * A plate's share: blows crack it by this much of its health (cracks show), but at ×{@link #PLATE_HIT} the boss is
     * dead long before a plate takes so much; only a fall breaks it ({@code BossParts.shatter}).
     */
    static final float PLATE_SHARE = 1.0F, HORN_SHARE = 1.0F;

    static final BossParts.Spec PARTS = parts();

    private static BossParts.Spec parts() {
        List<BossParts.Hitbox> boxes = new ArrayList<>();
        List<BossParts.Zone> zones = new ArrayList<>();
        for (String plate : PLATES) {
            boxes.add(BossParts.Hitbox.of(plate));
            zones.add(BossParts.Zone.breaks(plate, PLATE_HIT, PLATE_SHARE, HIDE_BARE).chips(Blocks.CALCITE.defaultBlockState()));
        }
        boxes.add(BossParts.Hitbox.of(HEAD, BROW));
        boxes.add(BossParts.Hitbox.of(JAW, BROW));
        boxes.add(BossParts.Hitbox.of(HORN_L));
        boxes.add(BossParts.Hitbox.of(HORN_R));
        boxes.add(BossParts.Hitbox.of(BODY, HIDE));
        for (String hoof : List.of(HOOF_FL, HOOF_FR, HOOF_BL, HOOF_BR)) boxes.add(BossParts.Hitbox.of(hoof, LEGS));
        zones.add(BossParts.Zone.breaks(BROW, BROW_HIT, 0.0F, BROW_HIT));
        zones.add(BossParts.Zone.breaks(HORN_L, HORN_HIT, HORN_SHARE, 0.0F).chips(Blocks.OBSIDIAN.defaultBlockState()));
        zones.add(BossParts.Zone.breaks(HORN_R, HORN_HIT, HORN_SHARE, 0.0F).chips(Blocks.OBSIDIAN.defaultBlockState()));
        zones.add(BossParts.Zone.breaks(HIDE, 1.0F, 0.0F, 1.0F));
        zones.add(BossParts.Zone.breaks(LEGS, 1.0F, 0.0F, 1.0F).chips(Blocks.BASALT.defaultBlockState()));
        return new BossParts.Spec(ExileFrontier.id(MODEL), SCALE, List.copyOf(boxes), List.copyOf(zones),
                Blocks.CALCITE.defaultBlockState(), SoundEvents.CALCITE_HIT, SoundEvents.BASALT_BREAK);
    }

    /**
     * What the clients play by entity event, each a clip of the same name on its "action" controller (the design's
     * events 70 to 77; 78, its death, plays on vanilla's death event; the rise is 79, the Ring Flare 80).
     */
    enum Act {
        CHARGE_WINDUP(SelenarchRig.CHARGE_WINDUP, 70), SKID(SelenarchRig.SKID, 71),
        BOUND_WINDUP(SelenarchRig.BOUND_WINDUP, 72), LAND(SelenarchRig.LAND, 73), HOOK(SelenarchRig.HOOK, 74),
        TOSS(SelenarchRig.TOSS, 75), FALLEN(SelenarchRig.FALLEN, 76), RETURN_WINDUP(SelenarchRig.RETURN_WINDUP, 77),
        RISE(SelenarchRig.RISE, 79), FLARE(SelenarchRig.FLARE, 80);

        final String clip;
        final byte event;

        Act(String clip, int event) {
            this.clip = clip;
            this.event = (byte) event;
        }
    }

    // ---- sounds (exile_frontier:entity.selenarch.<name>, as sounds.json registers them) ----

    /** Plays {@code exile_frontier:entity.selenarch.<name>} at {@code at}, muffled as the suit carries it. */
    static void sound(Level level, Vec3 at, String name, float volume, float pitch) {
        ResourceLocation id = ExileFrontier.id("entity." + MODEL + "." + name);
        SoundEvent sound = BuiltInRegistries.SOUND_EVENT.get(id);
        level.playSound(null, at.x, at.y, at.z, sound != null ? sound : SoundEvent.createVariableRangeEvent(id),
                SoundSource.HOSTILE, volume, pitch);
    }

    static final String S_RISE = "rise", S_CHARGE = "charge", S_SKID = "skid", S_FALL = "fall", S_LAND = "land",
            S_RING = "ring", S_DEATH = "death";

    // ---- particles (boss_particles/selenarch.json) ----

    static final String P_REGOLITH = "regolith_arc", P_SPARK = "glass_spark", P_RING = "horn_ring",
            P_BREATH = "frost_breath";
    /** Tells drawn on the floor: pale regolith dust, and the horns' teal light. */
    static final DustParticleOptions DUST = new DustParticleOptions(new Vector3f(0.84F, 0.82F, 0.76F), 1.6F);
    static final DustParticleOptions GLOW = new DustParticleOptions(new Vector3f(0.35F, 0.95F, 0.9F), 1.4F);
    private static final Map<String, ParticleOptions> FX = new ConcurrentHashMap<>();

    /** Its own particle {@code name}; its dust in the palette until its set ships, never a crash mid-fight. */
    static ParticleOptions fx(String name) {
        return FX.computeIfAbsent(name, n -> {
            try {
                return BossParticles.of(MODEL).get(n);
            } catch (IllegalStateException missing) {
                return n.equals(P_RING) ? GLOW : DUST;
            }
        });
    }

    // ---- controllers ----

    private static String anim(String clip) {
        return "animation." + MODEL + "." + clip;
    }

    private static final RawAnimation LOOP_IDLE = RawAnimation.begin().thenLoop(anim(IDLE));
    private static final RawAnimation LOOP_WALK = RawAnimation.begin().thenLoop(anim(WALK));
    private static final RawAnimation LOOP_CHARGE = RawAnimation.begin().thenLoop(anim(CHARGE));
    private static final RawAnimation LOOP_BOUND = RawAnimation.begin().thenLoop(anim(BOUND));
    private static final RawAnimation LOOP_FALL = RawAnimation.begin().thenLoop(anim(FALL));

    /**
     * Its controllers: its stance's loop on the world clock (braced, galloping, in the air, falling); one "action"
     * clip at a time by entity event, with no blend, so frame t shows t after its cue, when the server lands the blow;
     * the finisher's clips play on the same controller.
     */
    static void register(SelenarchEntity ram, AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new WorldClockController<>(ram, "move", 5, state -> state.setAndContinue(switch (ram.stance()) {
            case CHARGING -> LOOP_CHARGE;
            case AIRBORNE -> LOOP_BOUND;
            case FALLING -> LOOP_FALL;
            case BRACED -> state.isMoving() && !ram.revealing() ? LOOP_WALK : LOOP_IDLE;
        })));
        AnimationController<SelenarchEntity> action = new AnimationController<>(ram, "action", 0, state -> PlayState.STOP);
        for (Act act : Act.values()) action.triggerableAnim(act.clip, RawAnimation.begin().thenPlay(anim(act.clip)));
        action.triggerableAnim(HOOF_PIN, RawAnimation.begin().thenPlay(anim(HOOF_PIN)));
        action.triggerableAnim(DEATH, RawAnimation.begin().thenPlayAndHold(anim(DEATH)));
        controllers.add(BossFx.on(action)); // regolith arcs, glass sparks, horn rings: boss_drafts/selenarch.effects.json
    }

    /** Client: plays the clip entity event {@code id} names. True when the event was one of its acts. */
    static boolean play(SelenarchEntity ram, byte id) {
        for (Act act : Act.values()) {
            if (id == act.event) {
                ram.triggerAnim("action", act.clip);
                return true;
            }
        }
        if (id == EntityEvent.DEATH) ram.triggerAnim("action", DEATH);
        return false;
    }
}

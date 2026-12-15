package com.cybersicilian.exile_frontier.boss.anu;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.BossFx;
import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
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
 * Anu's rig in one place (docs/bosses/27-anu.md § Model, § Animations): the bone, clip and particle names his model
 * ({@code tools/textures/boss_drafts/anu*}) ships, his monster parts ({@link #PARTS}), what losing an arm costs
 * ({@link #LIMBS}), and his GeckoLib controllers.
 *
 * <p>The gold mask takes ×{@link #MASK_HIT} and cracks off at phase two (or once it has taken {@link #MASK_SHARE}), baring
 * the face under it (×1.0): the head's
 * hitbox lands on the mask until it is gone, then on the face. Each tusk breaks at {@link #TUSK_SHARE} and ends Gore on
 * its side. The arms are organic and break at the shoulder ({@link #ARM_SHARE}); the left one is torn off at phase
 * three whatever it took. The beam is a clang part (×0). The pans crack but hold. The heart is a ×{@link #HEART_HIT}
 * hitzone that only counts once it is spilled ({@code AnuEntity.hurtPart}).
 */
final class AnuRig {
    private AnuRig() {
    }

    /** The model, {@code geo/entity/anu.geo.json}, and the scale its renderer draws it at. */
    static final String MODEL = "anu";
    static final float SCALE = 1.0F;

    // ---- bones ----
    static final String BODY = "body", SHROUD = "shroud", SHROUD_TIP = "shroud_tip", HEAD = "head", MASK = "mask",
            FACE = "face", TUSK_L = "tusk_l", TUSK_R = "tusk_r", DISC = "disc", BEAM = "beam", CHAIN_L = "chain_l",
            CHAIN_R = "chain_r", PAN_L = "pan_l", PAN_R = "pan_r", HEART = "heart", FEATHER = "feather";
    static final String ARM_L = "arm_l", FOREARM_L = "forearm_l", HAND_L = "hand_l", ARM_R = "arm_r",
            FOREARM_R = "forearm_r", HAND_R = "hand_r";

    // ---- zones ----
    /** His wrappings: the body, the shroud and the neck crack (tear) with his health. */
    static final String LINEN = "linen";
    static final float MASK_HIT = 0.3F, HEART_HIT = 2.5F, PAN_HIT = 1.0F;
    static final float TUSK_SHARE = 0.03F, ARM_SHARE = 0.06F, MASK_SHARE = 0.08F;

    static final BossParts.Spec PARTS = new BossParts.Spec(ExileFrontier.id(MODEL), SCALE,
            List.of(BossParts.Hitbox.of(HEAD, MASK, FACE), BossParts.Hitbox.of(TUSK_L), BossParts.Hitbox.of(TUSK_R),
                    BossParts.Hitbox.of(BODY, LINEN), BossParts.Hitbox.of(SHROUD, LINEN),
                    BossParts.Hitbox.of(ARM_L), BossParts.Hitbox.of(FOREARM_L, ARM_L), BossParts.Hitbox.of(HAND_L, ARM_L),
                    BossParts.Hitbox.of(ARM_R), BossParts.Hitbox.of(FOREARM_R, ARM_R), BossParts.Hitbox.of(HAND_R, ARM_R),
                    BossParts.Hitbox.of(BEAM), BossParts.Hitbox.of(PAN_L), BossParts.Hitbox.of(PAN_R),
                    BossParts.Hitbox.of(HEART)),
            List.of(BossParts.Zone.breaks(LINEN, 1.0F, 0.0F, 1.0F),
                    BossParts.Zone.breaks(MASK, MASK_HIT, MASK_SHARE, 0.0F).chips(Blocks.GOLD_BLOCK.defaultBlockState()),
                    BossParts.Zone.breaks(FACE, 1.0F, 0.0F, 1.0F),
                    BossParts.Zone.breaks(TUSK_L, 1.0F, TUSK_SHARE, 0.0F).chips(Blocks.GOLD_BLOCK.defaultBlockState()),
                    BossParts.Zone.breaks(TUSK_R, 1.0F, TUSK_SHARE, 0.0F).chips(Blocks.GOLD_BLOCK.defaultBlockState()),
                    BossParts.Zone.breaks(ARM_L, 1.0F, ARM_SHARE, 0.0F),
                    BossParts.Zone.breaks(ARM_R, 1.0F, ARM_SHARE, 0.0F),
                    BossParts.Zone.breaks(BEAM, 0.0F, 0.0F, 0.0F).chips(Blocks.GOLD_BLOCK.defaultBlockState()),
                    BossParts.Zone.breaks(PAN_L, PAN_HIT, 0.0F, PAN_HIT).chips(Blocks.GOLD_BLOCK.defaultBlockState()),
                    BossParts.Zone.breaks(PAN_R, PAN_HIT, 0.0F, PAN_HIT).chips(Blocks.GOLD_BLOCK.defaultBlockState()),
                    BossParts.Zone.breaks(HEART, HEART_HIT, 0.0F, HEART_HIT)),
            Blocks.SOUL_SOIL.defaultBlockState(), SoundEvents.WOOL_HIT, SoundEvents.WOOL_BREAK);

    // ---- clips (animation.anu.<clip>) ----
    static final String IDLE = "idle", WALK = "drift", DEATH = "death";

    /**
     * What the clients play by entity event, each a clip of the same name on the "action" controller (the plan's
     * events 80 to 86; its death plays on vanilla's death event; the rise is 79; the rest are this slice's own).
     */
    enum Act {
        RISE("rise", 79), GROUND_HEART("ground", 80), SPILL("spill", 81), REGATHER("regather", 82),
        BOLT_WINDUP("bolt_windup", 83), GORE("gore", 84), SWEEP_L("sweep_l", 85), SWAP("swap", 86),
        ASH("ash", 88), SWEEP_R("sweep_r", 89), WEIGH("weigh", 90), GROUND_FEATHER("ground_feather", 91),
        LAST_WEIGHING("last_weighing", 92), TURN("turn", 93), STAGGER("stagger", 94),
        CALL("call", 95), REVIVE("revive", 96);

        final String clip;
        final byte event;

        Act(String clip, int event) {
            this.clip = clip;
            this.event = (byte) event;
        }
    }

    /** Ticks each clip runs to its blow, matching the choreography's impact marks (anu_clips.py). */
    static final int RISE_TICKS = 100, BOLT_TELL = 20, GORE_TELL = 16, SWEEP_TELL = 22, ASH_TELL = 24, RAISE_TELL = 24, SWAP_TICKS = 30,
            GROUND_TICKS = 30, SPILL_TICKS = 20, REGATHER_TICKS = 40, DEATH_TICKS = 120, LAST_RISE = 20;

    /** Losing an arm ends the Ankh Sweep on that side; a tusk is no limb, so Gore is checked by its zone. */
    static final Limbs LIMBS = Limbs.declare(PARTS.model(), Limbs.builder()
            .arm(ARM_L, Act.SWEEP_L.clip)
            .arm(ARM_R, Act.SWEEP_R.clip)
            .build());

    // ---- particles (boss_particles/anu.json) ----

    static final String P_BOLT = "sun_bolt", P_FEATHER = "feather_down", P_ASH = "soul_ash", P_RESIN = "resin_thread";
    /** Stand-ins until his set ships: never a crash mid-fight. */
    private static final DustParticleOptions GOLD = new DustParticleOptions(new Vector3f(0.94F, 0.73F, 0.23F), 1.4F);
    private static final DustParticleOptions SOUL = new DustParticleOptions(new Vector3f(0.25F, 0.82F, 0.82F), 1.4F);
    private static final Map<String, ParticleOptions> FX = new ConcurrentHashMap<>();

    static ParticleOptions fx(String name) {
        return FX.computeIfAbsent(name, n -> {
            try {
                return BossParticles.of(MODEL).get(n);
            } catch (IllegalStateException missing) {
                return n.equals(P_BOLT) ? GOLD : SOUL;
            }
        });
    }

    // ---- controllers ----

    private static String anim(String clip) {
        return "animation." + MODEL + "." + clip;
    }

    private static final RawAnimation LOOP_IDLE = RawAnimation.begin().thenLoop(anim(IDLE));
    private static final RawAnimation LOOP_DRIFT = RawAnimation.begin().thenLoop(anim(WALK));

    /**
     * His controllers: he floats (idle) or drifts after his target on the world clock; one "action" clip at a time
     * by entity event with no blend, so frame t shows t after its cue, when the server lands the blow. The beam's lean
     * is not a clip: {@code AnuGeoModel} turns it each frame from the synced lean.
     */
    static void register(AnuEntity anu, AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new WorldClockController<>(anu, "move", 5, state -> state.setAndContinue(
                state.isMoving() && !anu.revealing() ? LOOP_DRIFT : LOOP_IDLE)));
        AnimationController<AnuEntity> action = new AnimationController<>(anu, "action", 0, state -> PlayState.STOP);
        for (Act act : Act.values()) action.triggerableAnim(act.clip, RawAnimation.begin().thenPlay(anim(act.clip)));
        action.triggerableAnim(DEATH, RawAnimation.begin().thenPlayAndHold(anim(DEATH)));
        controllers.add(BossFx.on(action)); // sun bolts, soul ash, feather down: boss_drafts/anu.effects.json
    }

    /** Client: plays the clip entity event {@code id} names. True when the event was one of his acts. */
    static boolean play(AnuEntity anu, byte id) {
        for (Act act : Act.values()) {
            if (id == act.event) {
                anu.triggerAnim("action", act.clip);
                return true;
            }
        }
        if (id == EntityEvent.DEATH) anu.triggerAnim("action", DEATH);
        return false;
    }
}

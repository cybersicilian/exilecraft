package com.cybersicilian.exile_frontier.boss.dreadqueen;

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
 * The Dread Queen's rig in one place (docs/bosses/29-dread-queen.md § Model, § Animations): the bone, clip and particle
 * names her model ({@code tools/textures/boss_drafts/dread_queen*}) ships, her monster parts ({@link #PARTS}), what
 * losing her sword arm costs ({@link #LIMBS}), and her GeckoLib controllers. Her riders' rig is
 * {@link DreadRiderEntity}'s own.
 *
 * <p>The iron crown is a ×{@link #CROWN_HIT} plate that cracks off at phase two (or once it has taken
 * {@link #CROWN_SHARE}). The throne is part of her model, dread
 * stone that takes nothing (×0, a clang) and breaks up when she descends at phase three. Her sword arm is organic and
 * breaks to a stump at {@link #ARM_SHARE} or at phase three: Sweep goes to her left, with the staff. Her gown tears
 * with her health.
 *
 * <p>Her clips come seated (phases one and two, on the throne) and standing ({@code *_standing}, phase three, off it);
 * {@link Act#on(boolean)} picks. The plan's events 100 to 108 are the finisher's ({@code BossFinisher.MARK} to
 * {@code BREAK}), so hers are 110 on.
 */
final class DreadQueenRig {
    private DreadQueenRig() {
    }

    static final String MODEL = "dread_queen";
    static final float SCALE = 1.0F;

    // ---- bones ----
    static final String THRONE = "throne", BODY = "body", GOWN = "gown", GOWN_MID = "gown_mid", GOWN_HEM = "gown_hem",
            HEAD = "head", CROWN = "crown", STAFF = "staff", SKULL = "skull", SWORD = "sword", SWORD_BLADE = "sword_blade";
    static final String ARM_L = "arm_l", FOREARM_L = "forearm_l", HAND_L = "hand_l", ARM_R = "arm_r",
            FOREARM_R = "forearm_r", HAND_R = "hand_r";

    // ---- zones ----
    /** Her gown: body, gown tiers and head tear with her health. */
    static final String GOWN_ZONE = "gown";
    static final float CROWN_HIT = 0.3F, CROWN_SHARE = 0.06F, ARM_SHARE = 0.07F;
    /** A share no blow reaches: the throne breaks only when she descends (a zone breaks only with a share). */
    static final float NEVER = 100.0F;

    static final BossParts.Spec PARTS = new BossParts.Spec(ExileFrontier.id(MODEL), SCALE,
            List.of(BossParts.Hitbox.of(THRONE), BossParts.Hitbox.of(BODY, GOWN_ZONE), BossParts.Hitbox.of(GOWN, GOWN_ZONE),
                    BossParts.Hitbox.of(GOWN_MID, GOWN_ZONE), BossParts.Hitbox.of(HEAD, GOWN_ZONE),
                    BossParts.Hitbox.of(CROWN),
                    BossParts.Hitbox.of(ARM_L), BossParts.Hitbox.of(FOREARM_L, ARM_L), BossParts.Hitbox.of(HAND_L, ARM_L),
                    BossParts.Hitbox.of(ARM_R), BossParts.Hitbox.of(FOREARM_R, ARM_R), BossParts.Hitbox.of(HAND_R, ARM_R),
                    BossParts.Hitbox.of(SWORD_BLADE, ARM_R), BossParts.Hitbox.of(STAFF, ARM_L)),
            List.of(BossParts.Zone.breaks(GOWN_ZONE, 1.0F, 0.0F, 1.0F),
                    BossParts.Zone.breaks(THRONE, 0.0F, NEVER, 0.0F).chips(Blocks.POLISHED_DEEPSLATE.defaultBlockState()),
                    BossParts.Zone.breaks(CROWN, CROWN_HIT, CROWN_SHARE, 0.0F).chips(Blocks.IRON_BARS.defaultBlockState()),
                    BossParts.Zone.breaks(ARM_L, 1.0F, 0.0F, 1.0F),
                    BossParts.Zone.breaks(ARM_R, 1.0F, ARM_SHARE, 0.0F)),
            Blocks.POLISHED_DEEPSLATE.defaultBlockState(), SoundEvents.WITCH_HURT, SoundEvents.DEEPSLATE_BREAK);

    // ---- clips (animation.dread_queen.<clip>) ----
    static final String IDLE = "idle", STAND = "stand", WALK = "walk", DEATH = "death";

    /** What the clients play by entity event: 110 on (100 to 103 are the finisher's). */
    enum Act {
        RISE("rise", 110), SWEEP("sweep", 111), BOLT("bolt_windup", 112), COMMAND("command", 113),
        DESCEND("descend", 114), REVIEW("review", 115), SWEEP_STANDING("sweep_standing", 116),
        BOLT_STANDING("bolt_windup_standing", 117), COMMAND_STANDING("command_standing", 118),
        SWEEP_LEFT("sweep_left", 119), STAGGER("stagger", 120), STAGGER_STANDING("stagger_standing", 121);

        final String clip;
        final byte event;

        Act(String clip, int event) {
            this.clip = clip;
            this.event = (byte) event;
        }

        /** This blow as she gives it now: seated on the throne, or {@code standing} off it. */
        Act on(boolean standing) {
            if (!standing) return this;
            return switch (this) {
                case SWEEP -> SWEEP_STANDING;
                case BOLT -> BOLT_STANDING;
                case COMMAND -> COMMAND_STANDING;
                case STAGGER -> STAGGER_STANDING;
                default -> this;
            };
        }
    }

    /** Her finisher's clip (seated; the plan's Knighted), and the tick the sword is up. */
    static final String KNIGHT = "knight";
    static final int KNIGHT_IMPACT = 20;

    /** Ticks each clip runs to its blow, as the choreography's marks (dread_queen_clips.py). */
    static final int RISE_TICKS = 90, SWEEP_TELL = 22, BOLT_TELL = 20, COMMAND_TELL = 24, DESCEND_TICKS = 60,
            THRONE_BREAKS = 36, DEATH_TICKS = 110;

    /** The sword arm gone, Sweep is on the left with the staff. Her staff arm wounds and never breaks, so it costs no move. */
    static final Limbs LIMBS = Limbs.declare(PARTS.model(), Limbs.builder()
            .arm(ARM_R, Act.SWEEP.clip)
            .arm(ARM_L)
            .build());

    // ---- particles (boss_particles/dread_queen.json) ----

    static final String P_ASH = "crown_ash", P_DUST = "banner_dust", P_SPARK = "hoof_spark";
    /** Stand-ins until her set loads: never a crash mid-fight. */
    private static final DustParticleOptions PALE = new DustParticleOptions(new Vector3f(0.78F, 0.84F, 0.89F), 1.2F);
    private static final DustParticleOptions CRIMSON = new DustParticleOptions(new Vector3f(0.6F, 0.13F, 0.19F), 1.2F);
    private static final Map<String, ParticleOptions> FX = new ConcurrentHashMap<>();

    static ParticleOptions fx(String name) {
        return FX.computeIfAbsent(name, n -> {
            try {
                return BossParticles.of(MODEL).get(n);
            } catch (IllegalStateException missing) {
                return n.equals(P_DUST) ? CRIMSON : PALE;
            }
        });
    }

    // ---- controllers ----

    private static String anim(String clip) {
        return "animation." + MODEL + "." + clip;
    }

    private static final RawAnimation LOOP_IDLE = RawAnimation.begin().thenLoop(anim(IDLE));
    private static final RawAnimation LOOP_STAND = RawAnimation.begin().thenLoop(anim(STAND));
    private static final RawAnimation LOOP_WALK = RawAnimation.begin().thenLoop(anim(WALK));

    /**
     * Her controllers: seated (idle) on the throne; once she has descended, she stands or walks on the world clock. One
     * "action" clip at a time by entity event with no blend, so frame t shows t after its cue, when the server lands
     * the blow. Death holds.
     */
    static void register(DreadQueenEntity queen, AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new WorldClockController<>(queen, "move", 5, state -> state.setAndContinue(
                !queen.standing() ? LOOP_IDLE : state.isMoving() && !queen.revealing() ? LOOP_WALK : LOOP_STAND)));
        AnimationController<DreadQueenEntity> action = new AnimationController<>(queen, "action", 0, state -> PlayState.STOP);
        for (Act act : Act.values()) action.triggerableAnim(act.clip, RawAnimation.begin().thenPlay(anim(act.clip)));
        action.triggerableAnim(KNIGHT, RawAnimation.begin().thenPlayAndHold(anim(KNIGHT))); // Knighted's mark and seize
        action.triggerableAnim(DEATH, RawAnimation.begin().thenPlayAndHold(anim(DEATH)));
        controllers.add(BossFx.on(action)); // crown ash, banner dust, sparks off the sword: dread_queen.effects.json
    }

    /** Client: plays the clip entity event {@code id} names. True when the event was one of her acts. */
    static boolean play(DreadQueenEntity queen, byte id) {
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

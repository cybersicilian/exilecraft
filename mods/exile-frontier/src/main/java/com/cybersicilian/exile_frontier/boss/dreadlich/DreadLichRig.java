package com.cybersicilian.exile_frontier.boss.dreadlich;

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
 * The Dread Lich's rig in one place (docs/bosses/28-dread-lich.md § Model, § Animations): the bone, clip and particle
 * names his model ({@code tools/textures/boss_drafts/dread_lich*}) ships, his monster parts ({@link #PARTS}), what
 * losing his right arm costs ({@link #LIMBS}), and his GeckoLib controllers.
 *
 * <p>The iron ribs are a ×{@link #RIBS_HIT} plate that cracks off at phase two (or once it has taken
 * {@link #RIBS_SHARE}), baring the grave fire behind it at ×{@link #FIRE_HIT}. The staff breaks at {@link #STAFF_SHARE}
 * (Raise the Shallow is gone with it, #3106). The lantern takes ×1.0 and cracks but holds, so a hit on it shows from
 * across the court. His arms are organic: the right breaks to a stump at {@link #ARM_SHARE} or at phase three, which
 * ends Cold Skull; the left only wounds. His linen tears with his health.
 */
final class DreadLichRig {
    private DreadLichRig() {
    }

    static final String MODEL = "dread_lich";
    static final float SCALE = 1.0F;

    // ---- bones ----
    static final String BODY = "body", RIBS = "ribs", RIBS_FIRE = "ribs_fire", ROBE = "robe", ROBE_MID = "robe_mid",
            HEAD = "head", HOOD = "hood", FLAME = "flame", STAFF = "staff", LANTERN = "lantern", MANTLE = "mantle";
    static final String ARM_L = "arm_l", FOREARM_L = "forearm_l", HAND_L = "hand_l", ARM_R = "arm_r",
            FOREARM_R = "forearm_r", HAND_R = "hand_r";

    // ---- zones ----
    /** His linen: body, mantle, robe tiers and hood tear with his health. */
    static final String LINEN = "linen";
    static final float RIBS_HIT = 0.3F, FIRE_HIT = 1.5F, LANTERN_HIT = 1.0F;
    static final float RIBS_SHARE = 0.08F, STAFF_SHARE = 0.05F, ARM_SHARE = 0.07F;

    static final BossParts.Spec PARTS = new BossParts.Spec(ExileFrontier.id(MODEL), SCALE,
            List.of(BossParts.Hitbox.of(RIBS, RIBS, RIBS_FIRE), BossParts.Hitbox.of(BODY, LINEN),
                    BossParts.Hitbox.of(MANTLE, LINEN), BossParts.Hitbox.of(ROBE, LINEN),
                    BossParts.Hitbox.of(ROBE_MID, LINEN), BossParts.Hitbox.of(HEAD, LINEN), BossParts.Hitbox.of(HOOD, LINEN),
                    BossParts.Hitbox.of(ARM_L), BossParts.Hitbox.of(FOREARM_L, ARM_L), BossParts.Hitbox.of(HAND_L, ARM_L),
                    BossParts.Hitbox.of(ARM_R), BossParts.Hitbox.of(FOREARM_R, ARM_R), BossParts.Hitbox.of(HAND_R, ARM_R),
                    BossParts.Hitbox.of(STAFF), BossParts.Hitbox.of(LANTERN)),
            List.of(BossParts.Zone.breaks(LINEN, 1.0F, 0.0F, 1.0F),
                    BossParts.Zone.breaks(RIBS, RIBS_HIT, RIBS_SHARE, 0.0F).chips(Blocks.IRON_BARS.defaultBlockState()),
                    BossParts.Zone.weak(RIBS_FIRE, FIRE_HIT),
                    BossParts.Zone.breaks(STAFF, 1.0F, STAFF_SHARE, 0.0F).chips(Blocks.IRON_BARS.defaultBlockState()),
                    BossParts.Zone.breaks(LANTERN, LANTERN_HIT, 0.0F, LANTERN_HIT),
                    BossParts.Zone.breaks(ARM_L, 1.0F, 0.0F, 1.0F),
                    BossParts.Zone.breaks(ARM_R, 1.0F, ARM_SHARE, 0.0F).chips(Blocks.BONE_BLOCK.defaultBlockState())),
            Blocks.BONE_BLOCK.defaultBlockState(), SoundEvents.SKELETON_HURT, SoundEvents.BONE_BLOCK_BREAK);

    // ---- clips (animation.dread_lich.<clip>) ----
    static final String IDLE = "idle", WALK = "walk", DEATH = "death";

    /** What the clients play by entity event: the plan's events 90 to 96, the rest this slice's own below them. */
    enum Act {
        RISE("rise", 89), SKULL_WINDUP("skull_windup", 90), CHILL("chill", 91), RAISE("raise", 92),
        DISSOLVE("dissolve", 93), REFORM("reform", 94), UNMADE("unmade", 95), ROLLCALL("rollcall", 96),
        OSSUARY("ossuary", 88), WAIL("wail", 87), ENTOMB("entomb", 86), STAGGER("stagger", 85);

        final String clip;
        final byte event;

        Act(String clip, int event) {
            this.clip = clip;
            this.event = (byte) event;
        }
    }

    /** Ticks each clip runs to its blow, as the choreography's marks (dread_lich_clips.py). */
    static final int RISE_TICKS = 80, SKULL_TELL = 20, CHILL_TELL = 24, RAISE_TELL = 26, OSSUARY_TELL = 30,
            WAIL_TELL = 28, DISSOLVE_TICKS = 30, REFORM_TICKS = 40, UNMADE_TICKS = 100, DEATH_TICKS = 100,
            ENTOMB_IMPACT = 20, STAGGER_TICKS = 24;
    /** The Roll Call's nine beats: the first 20 ticks in, then one every 26 (the clip's 1.3 s). */
    static final int ROLL_FIRST = 20, ROLL_BEAT = 26, ROLL_BEATS = 9;

    /** The right arm gone, Cold Skull is gone with it. His left arm wounds and never breaks, so it costs no move. */
    static final Limbs LIMBS = Limbs.declare(PARTS.model(), Limbs.builder()
            .arm(ARM_R, Act.SKULL_WINDUP.clip)
            .arm(ARM_L)
            .build());

    // ---- particles (boss_particles/dread_lich.json) ----

    static final String P_FIRE = "grave_fire", P_DUST = "bone_dust", P_WISP = "cold_wisp";
    /** Stand-ins until his set loads: never a crash mid-fight. */
    private static final DustParticleOptions BLUE = new DustParticleOptions(new Vector3f(0.37F, 0.66F, 0.94F), 1.2F);
    private static final DustParticleOptions PALE = new DustParticleOptions(new Vector3f(0.88F, 0.85F, 0.77F), 1.2F);
    private static final Map<String, ParticleOptions> FX = new ConcurrentHashMap<>();

    static ParticleOptions fx(String name) {
        return FX.computeIfAbsent(name, n -> {
            try {
                return BossParticles.of(MODEL).get(n);
            } catch (IllegalStateException missing) {
                return n.equals(P_DUST) ? PALE : BLUE;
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
     * His controllers: he stands (idle) or walks on the world clock; one "action" clip at a time by entity event with
     * no blend, so frame t shows t after its cue, when the server lands the blow. Dissolve, Unmade and death hold.
     */
    static void register(DreadLichEntity lich, AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new WorldClockController<>(lich, "move", 5, state -> state.setAndContinue(
                state.isMoving() && !lich.revealing() ? LOOP_WALK : LOOP_IDLE)));
        AnimationController<DreadLichEntity> action = new AnimationController<>(lich, "action", 0, state -> PlayState.STOP);
        for (Act act : Act.values()) {
            RawAnimation clip = act == Act.DISSOLVE || act == Act.UNMADE
                    ? RawAnimation.begin().thenPlayAndHold(anim(act.clip)) : RawAnimation.begin().thenPlay(anim(act.clip));
            action.triggerableAnim(act.clip, clip);
        }
        action.triggerableAnim(DEATH, RawAnimation.begin().thenPlayAndHold(anim(DEATH)));
        controllers.add(BossFx.on(action)); // grave fire, bone dust, cold wisps: boss_drafts/dread_lich.effects.json
    }

    /** Client: plays the clip entity event {@code id} names. True when the event was one of his acts. */
    static boolean play(DreadLichEntity lich, byte id) {
        for (Act act : Act.values()) {
            if (id == act.event) {
                lich.triggerAnim("action", act.clip);
                return true;
            }
        }
        if (id == EntityEvent.DEATH) lich.triggerAnim("action", DEATH);
        return false;
    }
}

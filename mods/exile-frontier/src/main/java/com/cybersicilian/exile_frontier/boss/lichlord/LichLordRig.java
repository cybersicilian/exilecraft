package com.cybersicilian.exile_frontier.boss.lichlord;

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
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.level.block.Blocks;
import org.joml.Vector3f;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;

/**
 * The Lich Lord's rig in one place (docs/bosses/33-lich-lord.md § Model, § Animations).
 *
 * <p><b>Stand-in:</b> he has no model of his own yet. Until he does he is drawn with the Dread Lich's geometry, skin,
 * clips, particles and sounds at {@link #SCALE} (seven blocks tall), and his own parts and moves are laid on that
 * model's bones: its iron ribs are his black-glass cuirass (a ×{@link #CUIRASS_HIT} plate that cracks off at the
 * Exile and bares the phylactery at ×{@link #PHYLACTERY_HIT}), its hood is his crown (broken, Banish takes twice as
 * long to wind up), its left arm is his asking hand (broken to a stump at the Solitude, which ends Grasp), and its
 * staff and lantern are his sceptre. The art owed is listed in the plan.
 */
final class LichLordRig {
    private LichLordRig() {
    }

    /** The model he borrows. */
    static final String MODEL = "dread_lich";
    static final float SCALE = 1.4F;

    // ---- the borrowed model's bones ----
    static final String BODY = "body", RIBS = "ribs", RIBS_FIRE = "ribs_fire", ROBE = "robe", ROBE_MID = "robe_mid",
            HEAD = "head", HOOD = "hood", STAFF = "staff", LANTERN = "lantern", MANTLE = "mantle";
    static final String ARM_L = "arm_l", FOREARM_L = "forearm_l", HAND_L = "hand_l", ARM_R = "arm_r",
            FOREARM_R = "forearm_r", HAND_R = "hand_r";

    // ---- his zones ----
    static final String MANTLE_ZONE = "linen", CUIRASS = RIBS, PHYLACTERY = RIBS_FIRE, CROWN = "crown",
            ASKING_HAND = ARM_L, SCEPTRE = "sceptre";
    static final float CUIRASS_HIT = 0.3F, PHYLACTERY_HIT = 1.5F;
    static final float CUIRASS_SHARE = 0.08F, CROWN_SHARE = 0.05F, HAND_SHARE = 0.07F;

    static final BossParts.Spec PARTS = new BossParts.Spec(ExileFrontier.id(MODEL), SCALE,
            List.of(BossParts.Hitbox.of(RIBS, CUIRASS, PHYLACTERY), BossParts.Hitbox.of(BODY, MANTLE_ZONE),
                    BossParts.Hitbox.of(MANTLE, MANTLE_ZONE), BossParts.Hitbox.of(ROBE, MANTLE_ZONE),
                    BossParts.Hitbox.of(ROBE_MID, MANTLE_ZONE), BossParts.Hitbox.of(HEAD, MANTLE_ZONE),
                    BossParts.Hitbox.of(HOOD, CROWN),
                    BossParts.Hitbox.of(ARM_L), BossParts.Hitbox.of(FOREARM_L, ARM_L), BossParts.Hitbox.of(HAND_L, ARM_L),
                    BossParts.Hitbox.of(ARM_R), BossParts.Hitbox.of(FOREARM_R, ARM_R), BossParts.Hitbox.of(HAND_R, ARM_R),
                    BossParts.Hitbox.of(STAFF, SCEPTRE), BossParts.Hitbox.of(LANTERN, SCEPTRE)),
            List.of(BossParts.Zone.breaks(MANTLE_ZONE, 1.0F, 0.0F, 1.0F),
                    BossParts.Zone.breaks(CUIRASS, CUIRASS_HIT, CUIRASS_SHARE, 0.0F).chips(Blocks.BLACK_STAINED_GLASS.defaultBlockState()),
                    BossParts.Zone.weak(PHYLACTERY, PHYLACTERY_HIT),
                    BossParts.Zone.breaks(CROWN, 1.0F, CROWN_SHARE, 0.0F).chips(Blocks.IRON_BARS.defaultBlockState()),
                    BossParts.Zone.breaks(SCEPTRE, 1.0F, 0.0F, 1.0F),
                    BossParts.Zone.breaks(ARM_R, 1.0F, 0.0F, 1.0F),
                    BossParts.Zone.breaks(ASKING_HAND, 1.0F, HAND_SHARE, 0.0F).chips(Blocks.BONE_BLOCK.defaultBlockState())),
            Blocks.BONE_BLOCK.defaultBlockState(), SoundEvents.SKELETON_HURT, SoundEvents.BONE_BLOCK_BREAK);

    // ---- clips (the borrowed model's, animation.dread_lich.<clip>) ----
    static final String IDLE = "idle", WALK = "walk", DEATH = "death";

    /** What the clients play by entity event (the plan's 110 to 117, and two of this slice's own). */
    enum Act {
        RISE("rise", 109), LANCE("skull_windup", 110), SUNDER("chill", 111), GRASP("raise", 112), BANISH("wail", 113),
        LONG_NIGHT("ossuary", 114), SOLITUDE("rollcall", 115), BEREFT("unmade", 116), RECOVER("reform", 118),
        STAGGER("stagger", 119);

        final String clip;
        final byte event;

        Act(String clip, int event) {
            this.clip = clip;
            this.event = (byte) event;
        }
    }

    /** Ticks from each cue to its blow (the plan's tells; each at or over the Act 6 minimum). */
    static final int RISE_TICKS = 80, LANCE_TELL = 22, SUNDER_TELL = 30, GRASP_TELL = 26, BANISH_TELL = 40,
            NIGHT_TELL = 60, MASS_GRAVE_TELL = 30, STAGGER_TICKS = 24, DEATH_TICKS = 100;

    // ---- sounds and particles (the Dread Lich's, until his own) ----
    static final String S_RISE = "entity.dread_lich.rise", S_LANCE = "entity.dread_lich.skull",
            S_SUNDER = "entity.dread_lich.ossuary", S_GRASP = "entity.dread_lich.raise", S_BANISH = "entity.dread_lich.lid_slam",
            S_NIGHT = "entity.dread_lich.wail", S_SOLITUDE = "entity.dread_lich.dissolve", S_FOUND = "entity.dread_lich.reform",
            S_BEREFT = "entity.dread_lich.unmade", S_CRACK = "entity.dread_lich.crack", S_DEATH = "entity.dread_lich.death";
    static final String P_ASH = "bone_dust", P_THREAD = "cold_wisp", P_FIRE = "grave_fire";
    private static final DustParticleOptions PALE = new DustParticleOptions(new Vector3f(0.88F, 0.85F, 0.77F), 1.2F);
    private static final DustParticleOptions COLD = new DustParticleOptions(new Vector3f(0.75F, 0.80F, 0.95F), 1.0F);
    /** Banish's crimson thread: not one of the borrowed set. */
    static final DustParticleOptions CRIMSON = new DustParticleOptions(new Vector3f(0.70F, 0.05F, 0.10F), 1.3F);
    private static final Map<String, ParticleOptions> FX = new ConcurrentHashMap<>();

    static ParticleOptions fx(String name) {
        return FX.computeIfAbsent(name, n -> {
            try {
                return BossParticles.of(MODEL).get(n);
            } catch (RuntimeException missing) {
                return n.equals(P_ASH) ? PALE : COLD;
            }
        });
    }

    // ---- controllers ----

    private static String anim(String clip) {
        return "animation." + MODEL + "." + clip;
    }

    private static final RawAnimation LOOP_IDLE = RawAnimation.begin().thenLoop(anim(IDLE));
    private static final RawAnimation LOOP_WALK = RawAnimation.begin().thenLoop(anim(WALK));

    /** He stands or walks on the world clock; one "action" clip at a time by entity event. Bereft and death hold. */
    static void register(LichLordEntity lord, AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new WorldClockController<>(lord, "move", 5, state -> state.setAndContinue(
                state.isMoving() && !lord.revealing() ? LOOP_WALK : LOOP_IDLE)));
        AnimationController<LichLordEntity> action = new AnimationController<>(lord, "action", 0, state -> PlayState.STOP);
        for (Act act : Act.values()) {
            RawAnimation clip = act == Act.BEREFT
                    ? RawAnimation.begin().thenPlayAndHold(anim(act.clip)) : RawAnimation.begin().thenPlay(anim(act.clip));
            action.triggerableAnim(act.name(), clip);
        }
        action.triggerableAnim(DEATH, RawAnimation.begin().thenPlayAndHold(anim(DEATH)));
        controllers.add(BossFx.on(action));
    }

    /** Client: plays the clip entity event {@code id} names. True when the event was one of his acts. */
    static boolean play(LichLordEntity lord, byte id) {
        for (Act act : Act.values()) {
            if (id == act.event) {
                lord.triggerAnim("action", act.name());
                return true;
            }
        }
        if (id == EntityEvent.DEATH) lord.triggerAnim("action", DEATH);
        return false;
    }
}

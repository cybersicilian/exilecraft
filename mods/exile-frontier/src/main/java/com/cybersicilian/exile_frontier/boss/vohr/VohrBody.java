package com.cybersicilian.exile_frontier.boss.vohr;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.BossFx;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import com.cybersicilian.exile_frontier.boss.parts.Gait;
import com.cybersicilian.exile_frontier.boss.parts.Kneel;
import com.cybersicilian.exile_frontier.boss.parts.Limbs;
import com.cybersicilian.exile_frontier.boss.parts.WorldClockController;
import com.cybersicilian.exile_frontier.boss.vohr.VohrYmTeratEntity.Act;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;

/**
 * Vohr Ym Terat's body: her monster parts ({@link #PARTS}) and her clips' controllers, kept beside her entity so it
 * holds only her behaviour (docs/bosses/24-vohr-ym-terat.md § Model). The gold mask is a weak spot (×1.5, destroyed
 * once a fifth of her health has landed on it); the spike's spire breaks at 4% and takes Pierce with it; the scythe's
 * blade breaks at 6% and her sweeps fall back to the bare haft's reach; her left forearm, the hand that throws and
 * catches the spike, breaks at the elbow at 5% and takes Pierce with it (#2095). Her shadow, bodice, waist and skirts
 * are her costume, which cracks with her health. Her scythe arm carries no hitbox, so the six-block haft in her fist
 * never stands in for her body.
 */
final class VohrBody {
    private VohrBody() {
    }

    /** The spike's, the blade's and the left forearm's health, as shares of hers. */
    static final float SPIKE_SHARE = 0.04F, BLADE_SHARE = 0.06F, ARM_SHARE = 0.05F, LEG_SHARE = 0.05F;
    /** How much slower each lost shin leaves her: a dancer on her knees hauls herself along. */
    private static final float LEG_SLOW = 0.4F;

    static final BossParts.Spec PARTS = new BossParts.Spec(
            ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "vohr_ym_terat"), 1.0F,
            List.of(BossParts.Hitbox.of("mask"), BossParts.Hitbox.of("spike_tail", "spike"), BossParts.Hitbox.of("blade"),
                    BossParts.Hitbox.of("shade", "costume"), BossParts.Hitbox.of("bodice", "costume"),
                    BossParts.Hitbox.of("waist", "costume"), BossParts.Hitbox.of("hips", "costume"),
                    BossParts.Hitbox.of("left_forearm"), BossParts.Hitbox.of("left_shin"), BossParts.Hitbox.of("right_shin")),
            List.of(BossParts.Zone.breaks("costume", 1.0F, 0.0F, 1.0F),
                    BossParts.Zone.weak("mask", 1.5F).chips(Blocks.GOLD_BLOCK.defaultBlockState()),
                    BossParts.Zone.breaks("spike", 1.0F, SPIKE_SHARE, 0.0F).chips(Blocks.GOLD_BLOCK.defaultBlockState()),
                    BossParts.Zone.breaks("blade", 1.0F, BLADE_SHARE, 0.0F).chips(Blocks.IRON_BLOCK.defaultBlockState()),
                    BossParts.Zone.breaks("left_forearm", 1.0F, ARM_SHARE, 0.0F),
                    BossParts.Zone.breaks("left_shin", 1.0F, LEG_SHARE, 0.0F),
                    BossParts.Zone.breaks("right_shin", 1.0F, LEG_SHARE, 0.0F)),
            Blocks.QUARTZ_BLOCK.defaultBlockState(), BossSound.event("entity.vohr_ym_terat.hit"),
            BossSound.event("entity.vohr_ym_terat.part_break"));
    /**
     * Losing the blade, the spike or her left forearm makes her reel (Limbs); the blade takes only its reach. Pierce
     * needs both the spike and the hand that throws it, so either loss ends it, and in the Dissonant encore the spike
     * stays in her shadow ({@link #canPierce}); Limbs' moves list
     * a move as gone only once every limb that makes it is, so neither names it here. A shin broken at the knee brings
     * her to her knees (Kneel, #2093): the long step, the pirouette, the fouettés, the arabesque and the Turning, all
     * danced on pointe, are gone, and up close she chops the scythe down before her ({@link #KNEEL_STRIKE}). Both broken,
     * she topples forward onto the haft, its point biting into the floor ahead, and hauls herself by the hook, both
     * hands on the haft (Gait, #2736; tools/textures/hook_haul.py): her only blow is the sweep along the floor
     * ({@link #PRONE_STRIKE}).
     */
    static final Limbs LIMBS = Limbs.declare(PARTS.model(), Limbs.builder()
            .held("blade")
            .tail("spike", 0.0F)
            .arm("left_forearm")
            .kneels(LEG_SLOW, "left_shin", "right_shin", Act.LONG_STEP.clip, Act.PIROUETTE.clip, Act.FOUETTE.clip,
                    Act.SWEEP_HELD.clip, Act.TURNING.clip)
            .falls()
            .build());
    /** Her blow from her knees: the scythe brought down over her head into the floor before her, its long reach kept. */
    static final Kneel.Strike KNEEL_STRIKE = new Kneel.Strike(3.6, 2.0, 0.8F);
    /**
     * Her blow from the floor: the blade worked free, swung out to her right and swept across the floor before her,
     * edge leading; it comes through the front, where the blade's hitbox is on the clip's blow frame, in a wide ring.
     */
    static final Kneel.Strike PRONE_STRIKE = new Kneel.Strike(3.8, 2.6, 0.8F);

    /** Whether she can still throw the spike: it is whole and so is the hand that throws and catches it. */
    static boolean canPierce(VohrYmTeratEntity her) {
        return her.phase() < 3 && !her.parts().broken("spike") && !her.parts().broken("left_forearm");
    }

    /** A part gone: the mask rings as it cracks through, the spire snaps, the blade shears off its haft. */
    static void broken(ServerLevel level, String zone, Vec3 at) {
        level.sendParticles(VohrShadow.FX.get("glint"), at.x, at.y, at.z, 24, 0.4, 0.4, 0.4, 0.12);
        level.sendParticles(VohrShadow.FX.get("ink"), at.x, at.y, at.z, 16, 0.3, 0.3, 0.3, 0.05);
        switch (zone) {
            case "mask" -> BossSound.play(level, at, "entity.vohr_ym_terat.mask", 3.0F, 1.6F);
            case "spike" -> BossSound.play(level, at, "entity.vohr_ym_terat.spike_snap", 3.0F, 0.6F);
            case "left_forearm" -> BossSound.play(level, at, "entity.vohr_ym_terat.arm_snap", 3.0F, 0.7F);
            default -> BossSound.play(level, at, "entity.vohr_ym_terat.blade_shear", 2.0F, 1.5F);
        }
    }

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.vohr_ym_terat.idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("animation.vohr_ym_terat.walk");
    private static final RawAnimation SHADE = RawAnimation.begin().thenLoop("animation.vohr_ym_terat.shade");

    /**
     * Her controllers: idle or walk on the world clock; one "action" clip at a time by entity event, with no blend, so
     * each clip's frame t shows t after its cue, when the server lands the blow; and the shadow's wisps and the ruff's
     * breath on a controller of their own, under everything she does.
     */
    static void register(VohrYmTeratEntity her, AnimatableManager.ControllerRegistrar controllers) {
        // On one knee her arms brace and crutch on the scythe's butt (Kneel.base, Gait); fallen, she props on the haft
        // and hauls herself by its hook.
        controllers.add(new WorldClockController<>(her, "move", 5, state -> state.setAndContinue(
                Gait.base(her, "vohr_ym_terat", state, IDLE, her.revealing() ? IDLE : WALK))));
        // Both shins gone, she topples onto the haft, lies downed and pushes herself up on it, under what she does after.
        controllers.add(Gait.fall(her, "vohr_ym_terat"));
        AnimationController<VohrYmTeratEntity> action = new AnimationController<>(her, "action", 0, state -> PlayState.STOP);
        for (Act act : Act.values()) {
            action.triggerableAnim(act.clip, RawAnimation.begin().thenPlay("animation.vohr_ym_terat." + act.clip));
        }
        action.triggerableAnim("death", RawAnimation.begin().thenPlayAndHold("animation.vohr_ym_terat.death"));
        controllers.add(BossFx.on(action)); // ash, ink, glints and creaks: boss_drafts/vohr_ym_terat.effects.json
        controllers.add(BossFx.on(new AnimationController<>(her, "shade", 0, state -> state.setAndContinue(SHADE))));
        // Last, so her legs win: on her knees once a shin is lost, whatever she dances above them (Kneel, #2093).
        controllers.add(Kneel.controller(her, "vohr_ym_terat"));
        controllers.add(Gait.legs(her, "vohr_ym_terat")); // fallen, her stumps lie out behind and drag
    }

    /** Whether {@code act}'s clip plays now: fallen, her body lies on the floor, so only her sweep from there does. */
    static boolean shows(VohrYmTeratEntity her, Act act) {
        return !her.gait().prone() || act == Act.PRONE_STRIKE;
    }

    /** Client: plays the clip entity event {@code id} names. True when the event was one of her acts. */
    static boolean play(VohrYmTeratEntity her, byte id) {
        for (Act act : Act.values()) {
            if (id == act.event()) {
                if (act == Act.PIERCE) her.pierceAt = her.tickCount;
                if (act == Act.UNPAID) her.unpaidAt = her.tickCount;
                if (shows(her, act)) her.triggerAnim("action", act.clip);
                return true;
            }
        }
        if (id == EntityEvent.DEATH && !her.gait().prone()) her.triggerAnim("action", "death"); // fallen, she dies where she lies
        return false;
    }
}

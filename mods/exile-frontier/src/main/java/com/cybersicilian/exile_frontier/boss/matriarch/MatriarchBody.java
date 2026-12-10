package com.cybersicilian.exile_frontier.boss.matriarch;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.BossFx;
import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import com.cybersicilian.exile_frontier.boss.matriarch.SplinterMatriarchEntity.Act;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import com.cybersicilian.exile_frontier.boss.parts.Limbs;
import com.cybersicilian.exile_frontier.boss.parts.WorldClockController;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;

/**
 * The Splinter Matriarch's body: her monster parts ({@link #PARTS}) and her clips' controllers, kept beside her
 * entity so it holds only her behaviour. Hits on her head, thorax and abdomen are plain; the Splinter Core is a weak
 * spot (×2); each of the five spires breaks at 4% of her health taken on it, and each of her eight legs at 3%, snapping
 * off at the hip: every leg lost slows her, lists her toward that side and sinks her; with four gone she lies on her
 * belly, and with one side's four gone she rolls onto it, dragged by the legs she has left ({@link #LIMBS}, {@code Sag}).
 */
final class MatriarchBody {
    /** Her own particles (boss_particles/splinter_matriarch.json). */
    private static final BossParticles.Set FX = BossParticles.of("splinter_matriarch");
    private MatriarchBody() {
    }

    private static final List<String> SPIRES = List.of("spire_a", "spire_b1", "spire_b2", "spire_c1", "spire_c2");
    /** A spire's health, as a share of hers. */
    private static final float SPIRE_SHARE = 0.04F;
    /** Her legs, by the femur each hangs from (Ian, 2026-12-03: "respond to the loss of limbs"). */
    private static final List<String> LEGS = List.of("leg_l1_femur", "leg_l2_femur", "leg_l3_femur", "leg_l4_femur",
            "leg_r1_femur", "leg_r2_femur", "leg_r3_femur", "leg_r4_femur");
    /** A leg's health, as a share of hers. */
    private static final float LEG_SHARE = 0.03F;
    /**
     * Her fangs and spinnerets are parts of their own (#2059): both fangs broken, no more venom spit and a weaker
     * drop-bite; both spinnerets broken, no more web shots. Each takes this share of her health.
     */
    static final List<String> FANGS = List.of("fang_l", "fang_r"), SPINNERETS = List.of("spinneret_l", "spinneret_r");
    private static final float TOOL_SHARE = 0.02F;

    static final BossParts.Spec PARTS = new BossParts.Spec(
            ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "splinter_matriarch"), 1.0F, hitboxes(), zones(),
            Blocks.PURPLE_TERRACOTTA.defaultBlockState(), SoundEvents.AMETHYST_BLOCK_HIT, SoundEvents.AMETHYST_CLUSTER_BREAK);
    /** Every leg she loses slows her by 6% of her speed, and her body hangs on the rest ({@code Sag}, #2737). */
    static final Limbs LIMBS = Limbs.declare(PARTS.model(), Limbs.builder()
            .legs(0.06F, "leg_l1_femur", "leg_l2_femur", "leg_l3_femur", "leg_l4_femur",
                    "leg_r1_femur", "leg_r2_femur", "leg_r3_femur", "leg_r4_femur")
            .build());

    /**
     * Legs lost from which she can't hold a strand or a wall (Ian, 2026-12-03: "legs are her grip"): she falls Dropped
     * and fights from the floor, so melee can bring her down as snapping a peg does. The shatter's reform regrows them.
     */
    static final int GRIP_LEGS = 4;

    /** Both fangs broken: she can't spit venom, and her drop-bite only bruises. */
    static boolean fangless(SplinterMatriarchEntity her) {
        return FANGS.stream().allMatch(her.parts()::broken);
    }

    /** Both spinnerets broken: she can't shoot web. */
    static boolean dry(SplinterMatriarchEntity her) {
        return SPINNERETS.stream().allMatch(her.parts()::broken);
    }

    /** Whether she has lost the legs to hold on with ({@link #GRIP_LEGS}). */
    static boolean gripless(SplinterMatriarchEntity her) {
        return LIMBS.lost(her.parts(), Limbs.Kind.LEG) >= GRIP_LEGS;
    }

    /** Her chitin is one plain zone ("carapace", no bone of that name, so it cracks with her health), the rest their own. */
    private static List<BossParts.Hitbox> hitboxes() {
        List<BossParts.Hitbox> out = new ArrayList<>(List.of(BossParts.Hitbox.of("head", "carapace"),
                BossParts.Hitbox.of("thorax", "carapace"), BossParts.Hitbox.of("abdomen", "carapace"),
                BossParts.Hitbox.of("core")));
        for (String spire : SPIRES) out.add(BossParts.Hitbox.of(spire));
        for (String leg : LEGS) out.add(BossParts.Hitbox.of(leg));
        for (String tool : FANGS) out.add(BossParts.Hitbox.of(tool));
        for (String tool : SPINNERETS) out.add(BossParts.Hitbox.of(tool));
        return out;
    }

    private static List<BossParts.Zone> zones() {
        List<BossParts.Zone> out = new ArrayList<>(List.of(BossParts.Zone.breaks("carapace", 1.0F, 0.0F, 1.0F),
                BossParts.Zone.weak("core", 2.0F).chips(Blocks.AMETHYST_BLOCK.defaultBlockState())));
        for (String spire : SPIRES) {
            out.add(BossParts.Zone.breaks(spire, 1.0F, SPIRE_SHARE, 0.0F).chips(Blocks.AMETHYST_CLUSTER.defaultBlockState()));
        }
        for (String leg : LEGS) out.add(BossParts.Zone.breaks(leg, 1.0F, LEG_SHARE, 0.0F));
        for (String tool : FANGS) out.add(BossParts.Zone.breaks(tool, 1.0F, TOOL_SHARE, 0.0F));
        for (String tool : SPINNERETS) out.add(BossParts.Zone.breaks(tool, 1.0F, TOOL_SHARE, 0.0F));
        return out;
    }

    /** A spire broken off throws no more shards; a leg snaps off at the hip; the core cracked through rings out. */
    static void broken(ServerLevel level, String zone, Vec3 at) {
        level.sendParticles(FX.get("glint"), at.x, at.y, at.z, 20, 0.4, 0.4, 0.4, 0.12);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.HOSTILE, 3.0F,
                zone.equals("core") ? 0.5F : 1.4F);
    }

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.splinter_matriarch.idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("animation.splinter_matriarch.walk");
    private static final RawAnimation HANG_CLIP = RawAnimation.begin().thenLoop("animation.splinter_matriarch.hang");

    /**
     * Her controllers: idle or walk on the world clock; one "action" clip at a time by entity event (the pounce holds
     * her in the air until she lands); and the hang, on its own controller so every other clip plays the same hanging
     * or standing.
     */
    static void register(SplinterMatriarchEntity her, AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new WorldClockController<>(her, "move", 4, state -> state.setAndContinue(her.moving() ? WALK : IDLE)));
        AnimationController<SplinterMatriarchEntity> action = new AnimationController<>(her, "action", 0, state -> PlayState.STOP);
        for (Act act : Act.values()) {
            String clip = "animation.splinter_matriarch." + act.clip;
            action.triggerableAnim(act.clip, act == Act.POUNCE ? RawAnimation.begin().thenPlayAndHold(clip)
                    : RawAnimation.begin().thenPlay(clip));
        }
        action.triggerableAnim("death", RawAnimation.begin().thenPlayAndHold("animation.splinter_matriarch.death"));
        controllers.add(BossFx.on(action)); // the shards' chimes, the silk and the snaps: boss_drafts/splinter_matriarch.effects.json
        // Upside down under her web: only the root; the controller's blend turns her over as she lets go or takes hold.
        controllers.add(new AnimationController<>(her, "orient", 5,
                state -> her.hanging() ? state.setAndContinue(HANG_CLIP) : PlayState.STOP));
    }

    /** Client: plays the clip entity event {@code id} names. True when the event was one of her acts. */
    static boolean play(SplinterMatriarchEntity her, byte id) {
        for (Act act : Act.values()) {
            if (id == act.event()) {
                if (act == Act.VOLLEY) her.volleyAt = her.tickCount;
                her.triggerAnim("action", act.clip);
                return true;
            }
        }
        if (id == EntityEvent.DEATH) her.triggerAnim("action", "death");
        return false;
    }
}

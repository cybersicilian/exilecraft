package com.cybersicilian.exile_frontier.boss.matriarch;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.BossFx;
import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import com.cybersicilian.exile_frontier.boss.matriarch.SplinterMatriarchEntity.Act;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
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
 * spot (×2); each of the five spires breaks at 4% of her health taken on it.
 */
final class MatriarchBody {
    /** Her own particles (boss_particles/splinter_matriarch.json). */
    private static final BossParticles.Set FX = BossParticles.of("splinter_matriarch");
    private MatriarchBody() {
    }

    private static final List<String> SPIRES = List.of("spire_a", "spire_b1", "spire_b2", "spire_c1", "spire_c2");
    /** A spire's health, as a share of hers. */
    private static final float SPIRE_SHARE = 0.04F;

    static final BossParts.Spec PARTS = new BossParts.Spec(
            ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "splinter_matriarch"), 1.0F, hitboxes(), zones(),
            Blocks.PURPLE_TERRACOTTA.defaultBlockState(), SoundEvents.AMETHYST_BLOCK_HIT, SoundEvents.AMETHYST_CLUSTER_BREAK);

    /** Her chitin is one plain zone ("carapace", no bone of that name, so it cracks with her health), the rest their own. */
    private static List<BossParts.Hitbox> hitboxes() {
        List<BossParts.Hitbox> out = new ArrayList<>(List.of(BossParts.Hitbox.of("head", "carapace"),
                BossParts.Hitbox.of("thorax", "carapace"), BossParts.Hitbox.of("abdomen", "carapace"),
                BossParts.Hitbox.of("core")));
        for (String spire : SPIRES) out.add(BossParts.Hitbox.of(spire));
        return out;
    }

    private static List<BossParts.Zone> zones() {
        List<BossParts.Zone> out = new ArrayList<>(List.of(BossParts.Zone.breaks("carapace", 1.0F, 0.0F, 1.0F),
                BossParts.Zone.weak("core", 2.0F).chips(Blocks.AMETHYST_BLOCK.defaultBlockState())));
        for (String spire : SPIRES) {
            out.add(BossParts.Zone.breaks(spire, 1.0F, SPIRE_SHARE, 0.0F).chips(Blocks.AMETHYST_CLUSTER.defaultBlockState()));
        }
        return out;
    }

    /** A spire broken off throws no more shards; the core cracked through rings out. */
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

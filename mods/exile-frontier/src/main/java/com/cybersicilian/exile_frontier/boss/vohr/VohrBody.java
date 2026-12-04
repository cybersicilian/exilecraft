package com.cybersicilian.exile_frontier.boss.vohr;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.BossFx;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import com.cybersicilian.exile_frontier.boss.parts.Limbs;
import com.cybersicilian.exile_frontier.boss.parts.WorldClockController;
import com.cybersicilian.exile_frontier.boss.vohr.VohrYmTeratEntity.Act;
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
 * Vohr Ym Terat's body: her monster parts ({@link #PARTS}) and her clips' controllers, kept beside her entity so it
 * holds only her behaviour (docs/bosses/24-vohr-ym-terat.md § Model). The gold mask is a weak spot (×1.5, destroyed
 * once a fifth of her health has landed on it); the spike's spire breaks at 4% and takes Pierce with it; the scythe's
 * blade breaks at 6% and her sweeps fall back to the bare haft's reach. Her shadow, bodice, waist and skirts are her
 * costume, which cracks with her health. Her arms carry no hitbox, so the six-block haft in her fist never stands in
 * for her body.
 */
final class VohrBody {
    private VohrBody() {
    }

    /** The spike's and the blade's health, as shares of hers. */
    static final float SPIKE_SHARE = 0.04F, BLADE_SHARE = 0.06F;

    static final BossParts.Spec PARTS = new BossParts.Spec(
            ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "vohr_ym_terat"), 1.0F,
            List.of(BossParts.Hitbox.of("mask"), BossParts.Hitbox.of("spike_tail", "spike"), BossParts.Hitbox.of("blade"),
                    BossParts.Hitbox.of("shade", "costume"), BossParts.Hitbox.of("bodice", "costume"),
                    BossParts.Hitbox.of("waist", "costume"), BossParts.Hitbox.of("hips", "costume")),
            List.of(BossParts.Zone.breaks("costume", 1.0F, 0.0F, 1.0F),
                    BossParts.Zone.weak("mask", 1.5F).chips(Blocks.GOLD_BLOCK.defaultBlockState()),
                    BossParts.Zone.breaks("spike", 1.0F, SPIKE_SHARE, 0.0F).chips(Blocks.GOLD_BLOCK.defaultBlockState()),
                    BossParts.Zone.breaks("blade", 1.0F, BLADE_SHARE, 0.0F).chips(Blocks.IRON_BLOCK.defaultBlockState())),
            Blocks.QUARTZ_BLOCK.defaultBlockState(), SoundEvents.CALCITE_HIT, SoundEvents.AMETHYST_CLUSTER_BREAK);
    /** Losing the blade or the spike makes her reel (Limbs); the spike takes Pierce with it, the blade only its reach. */
    static final Limbs LIMBS = Limbs.declare(PARTS.model(), Limbs.builder()
            .held("blade")
            .tail("spike", 0.0F, "pierce")
            .build());

    /** A part gone: the mask rings as it cracks through, the spire snaps, the blade shears off its haft. */
    static void broken(ServerLevel level, String zone, Vec3 at) {
        level.sendParticles(VohrShadow.FX.get("glint"), at.x, at.y, at.z, 24, 0.4, 0.4, 0.4, 0.12);
        level.sendParticles(VohrShadow.FX.get("ink"), at.x, at.y, at.z, 16, 0.3, 0.3, 0.3, 0.05);
        switch (zone) {
            case "mask" -> level.playSound(null, at.x, at.y, at.z, SoundEvents.BELL_BLOCK, SoundSource.HOSTILE, 3.0F, 1.6F);
            case "spike" -> level.playSound(null, at.x, at.y, at.z, SoundEvents.CHAIN_BREAK, SoundSource.HOSTILE, 3.0F, 0.6F);
            default -> level.playSound(null, at.x, at.y, at.z, SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 2.0F, 1.5F);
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
        controllers.add(new WorldClockController<>(her, "move", 5,
                state -> state.setAndContinue(state.isMoving() && !her.revealing() ? WALK : IDLE)));
        AnimationController<VohrYmTeratEntity> action = new AnimationController<>(her, "action", 0, state -> PlayState.STOP);
        for (Act act : Act.values()) {
            action.triggerableAnim(act.clip, RawAnimation.begin().thenPlay("animation.vohr_ym_terat." + act.clip));
        }
        action.triggerableAnim("death", RawAnimation.begin().thenPlayAndHold("animation.vohr_ym_terat.death"));
        controllers.add(BossFx.on(action)); // ash, ink, glints and creaks: boss_drafts/vohr_ym_terat.effects.json
        controllers.add(BossFx.on(new AnimationController<>(her, "shade", 0, state -> state.setAndContinue(SHADE))));
    }

    /** Client: plays the clip entity event {@code id} names. True when the event was one of her acts. */
    static boolean play(VohrYmTeratEntity her, byte id) {
        for (Act act : Act.values()) {
            if (id == act.event()) {
                if (act == Act.PIERCE) her.pierceAt = her.tickCount;
                if (act == Act.UNPAID) her.unpaidAt = her.tickCount;
                her.triggerAnim("action", act.clip);
                return true;
            }
        }
        if (id == EntityEvent.DEATH) her.triggerAnim("action", "death");
        return false;
    }
}

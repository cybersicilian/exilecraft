package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * An empty hand used on someone or something (#2421): Deep Breaths' Share a Breath (clear a choking ally's lungs),
 * Under Pressure's Pass the Air (give an ally underwater half your breath), Antivenom's Suck It Out (take an ally's
 * poison into yourself), Afterglow's Take Their Dose (half an irradiated ally's dose becomes yours) and Bomb Squad's Hot Potato (pick up a primed TNT and throw it, its fuse still burning).
 */
public final class TouchPerks {
    public static final String SHARE_A_BREATH = "deep_breaths.share_a_breath", PASS_THE_AIR = "under_pressure.pass_the_air",
            SUCK_IT_OUT = "antivenom.suck_it_out", HOT_POTATO = "bomb_squad.hot_potato",
            TAKE_THEIR_DOSE = "afterglow.take_their_dose";
    /** Take Their Dose: half the radiation an ally has built up (not a sickness that has set in) moves to you. */
    private static boolean takeDose(ServerPlayer p, Player ally) {
        if (!(ally instanceof ServerPlayer other) || !ExileSkills.has(p, TAKE_THEIR_DOSE)) return false;
        var theirs = com.cybersicilian.exile_core.body.ExileBody.data(other).sicknesses();
        double half = theirs.exposure(com.cybersicilian.exile.rules.body.Sickness.RADIATION_SICKNESS) / 2;
        if (half <= 0) return false;
        theirs.ease(com.cybersicilian.exile.rules.body.Sickness.RADIATION_SICKNESS, half, 0);
        com.cybersicilian.exile_core.body.ExileBody.expose(p, com.cybersicilian.exile.rules.body.Sickness.RADIATION_SICKNESS, half);
        p.level().playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.6F, 0.5F);
        return true;
    }

    /** Hot Potato: how hard the TNT is thrown along your look. */
    static final double THROW = 1.1;

    private TouchPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(TouchPerks::onInteract);
    }

    private static void onInteract(PlayerInteractEvent.EntityInteract e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p) || !p.getMainHandItem().isEmpty()
                || !NicheActs.real(p)) return;
        boolean done = switch (e.getTarget()) {
            case PrimedTnt tnt -> hotPotato(p, tnt);
            case Player ally -> breathe(p, ally) || suckOut(p, ally) || takeDose(p, ally);
            default -> false;
        };
        if (done) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    /** Share a Breath above water, Pass the Air below it. */
    private static boolean breathe(ServerPlayer p, Player ally) {
        if (ally.getAirSupply() >= ally.getMaxAirSupply()) return false;
        if (!ally.isEyeInFluid(FluidTags.WATER)) {
            // Choking on smoke, dust or thin air (body/AreaExposure drains it): a breath of yours clears their lungs.
            if (!ExileSkills.has(p, SHARE_A_BREATH)) return false;
            ally.setAirSupply(ally.getMaxAirSupply());
        } else {
            if (!ExileSkills.has(p, PASS_THE_AIR)) return false;
            int give = Math.min(p.getAirSupply() / 2, ally.getMaxAirSupply() - ally.getAirSupply());
            if (give <= 0) return false;
            p.setAirSupply(p.getAirSupply() - give);
            ally.setAirSupply(ally.getAirSupply() + give);
        }
        p.level().playSound(null, ally.blockPosition(), SoundEvents.PLAYER_BREATH, SoundSource.PLAYERS, 0.8F, 0.9F);
        return true;
    }

    /** Suck It Out: the ally's poison, as long as it had left, is yours now. */
    private static boolean suckOut(ServerPlayer p, Player ally) {
        MobEffectInstance poison = ally.getEffect(MobEffects.POISON);
        if (poison == null || !ExileSkills.has(p, SUCK_IT_OUT)) return false;
        ally.removeEffect(MobEffects.POISON);
        p.addEffect(new MobEffectInstance(MobEffects.POISON, poison.getDuration(), poison.getAmplifier()));
        p.level().playSound(null, p.blockPosition(), SoundEvents.GENERIC_DRINK, SoundSource.PLAYERS, 0.6F, 0.6F);
        return true;
    }

    /** Take Their Dose: half the radiation an ally has built up (not a sickness that has set in) moves to you. */
    private static boolean takeDose(ServerPlayer p, Player ally) {
        if (!(ally instanceof ServerPlayer other) || !ExileSkills.has(p, TAKE_THEIR_DOSE)) return false;
        var theirs = com.cybersicilian.exile_core.body.ExileBody.data(other).sicknesses();
        double half = theirs.exposure(com.cybersicilian.exile.rules.body.Sickness.RADIATION_SICKNESS) / 2;
        if (half <= 0) return false;
        theirs.ease(com.cybersicilian.exile.rules.body.Sickness.RADIATION_SICKNESS, half, 0);
        com.cybersicilian.exile_core.body.ExileBody.expose(p, com.cybersicilian.exile.rules.body.Sickness.RADIATION_SICKNESS, half);
        p.level().playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.6F, 0.5F);
        return true;
    }

    /** Hot Potato: the TNT leaves your hands along your look, burning down from where its fuse was. */
    private static boolean hotPotato(ServerPlayer p, PrimedTnt tnt) {
        if (!ExileSkills.has(p, HOT_POTATO)) return false;
        tnt.setPos(p.getX(), p.getEyeY() - 0.3, p.getZ());
        tnt.setDeltaMovement(p.getLookAngle().scale(THROW));
        tnt.hurtMarked = true;
        p.swing(InteractionHand.MAIN_HAND, true);
        return true;
    }
}

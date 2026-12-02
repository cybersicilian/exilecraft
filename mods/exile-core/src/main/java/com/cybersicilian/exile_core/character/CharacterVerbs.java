package com.cybersicilian.exile_core.character;

import com.cybersicilian.exile.rules.character.Effects;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.data.PlayerData;
import com.cybersicilian.exile_core.hints.ExileHints;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

/**
 * The verbs a lever set names that need code of their own (docs/characters.md); everything else a species or trait
 * does is an attribute, sickness or damage lever. Ticked once a second for each player.
 */
final class CharacterVerbs {
    /** Mosskin: standing in daylight under open sky feeds you. */
    static final String SUN_FED = "sun_fed";
    /** Tidekin: ten minutes out of water and rain leave you slow and weak until you are wet again. */
    static final String DRIES_OUT = "dries_out";
    /** Delver: out from under the sky (underground, indoors) you see in the dark. */
    static final String DARKSIGHT = "darksight";
    /** Delver: open daylight saps your strength. */
    static final String SUN_BLIND = "sun_blind";
    /** Cinderborn: water and rain sap your strength and slow you while you are wet. */
    static final String DOUSED = "doused";

    /** A share of the calorie reserve the sun gives each second (about half of it over a sunny day's ten minutes). */
    static final double SUN_SHARE_PER_SECOND = 0.0008;
    static final int DRY_TICKS = 20 * 60 * 10;

    private CharacterVerbs() {}

    static void tick(ServerPlayer p) {
        if (!Characters.created(p)) return;
        Effects fx = Characters.effects(p);
        if (fx.has(SUN_FED)) sunFeed(p);
        if (fx.has(DRIES_OUT)) dryOut(p);
        if (fx.has(DARKSIGHT)) darksight(p);
        if (fx.has(SUN_BLIND) && underOpenDay(p)) sap(p, false);
        if (fx.has(DOUSED) && p.isInWaterRainOrBubble()) sap(p, true);
    }

    private static boolean underOpenDay(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        return level.isDay() && !level.isRainingAt(p.blockPosition()) && level.canSeeSky(p.blockPosition().above());
    }

    /** Night vision while no sky is overhead; long enough not to flicker, ambient so a drunk potion is never taken. */
    private static void darksight(ServerPlayer p) {
        boolean dark = !p.serverLevel().canSeeSky(p.blockPosition().above());
        MobEffectInstance on = p.getEffect(MobEffects.NIGHT_VISION);
        if (dark && (on == null || on.isAmbient() && on.getDuration() < 300)) {
            p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 400, 0, true, false, true));
        } else if (!dark && on != null && on.isAmbient()) {
            p.removeEffect(MobEffects.NIGHT_VISION);
        }
    }

    /** A species' price that saps strength for as long as its condition holds (and slows too, if {@code slow}). */
    private static void sap(ServerPlayer p, boolean slow) {
        p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0, true, false, true));
        if (slow) p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 0, true, false, true));
    }

    private static void sunFeed(ServerPlayer p) {
        if (!underOpenDay(p)) return;
        PlayerData data = ExileXp.of(p);
        if (data.needsOff()) return;
        data.calories().eat(data.calories().max() * SUN_SHARE_PER_SECOND);
    }

    private static void dryOut(ServerPlayer p) {
        CharacterData d = p.getData(Characters.DATA);
        if (p.isInWaterRainOrBubble()) {
            d.dryTicks = 0;
            return;
        }
        d.dryTicks += 20;
        if (d.dryTicks < DRY_TICKS) return;
        if (d.dryTicks == DRY_TICKS) {   // gills going dry flop like a landed fish; the Notes say why, once
            p.playNotifySound(SoundEvents.COD_FLOP, SoundSource.PLAYERS, 0.8F, 0.8F);
            ExileHints.fire(p, "exile_core:character", "drying");
        }
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 0, true, false, true));
        p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0, true, false, true));
    }
}

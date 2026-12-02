package com.cybersicilian.exile_core.character;

import com.cybersicilian.exile.rules.character.Effects;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.data.PlayerData;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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

    /** A share of the calorie reserve the sun gives each second (about half of it over a sunny day's ten minutes). */
    static final double SUN_SHARE_PER_SECOND = 0.0008;
    static final int DRY_TICKS = 20 * 60 * 10;

    private CharacterVerbs() {}

    static void tick(ServerPlayer p) {
        if (!Characters.created(p)) return;
        Effects fx = Characters.effects(p);
        if (fx.has(SUN_FED)) sunFeed(p);
        if (fx.has(DRIES_OUT)) dryOut(p);
    }

    private static void sunFeed(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        if (!level.isDay() || level.isRainingAt(p.blockPosition()) || !level.canSeeSky(p.blockPosition().above())) return;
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
        if (d.dryTicks == DRY_TICKS) p.displayClientMessage(Component.translatable("exile_core.character.drying"), true);
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 0, true, false, true));
        p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0, true, false, true));
    }
}

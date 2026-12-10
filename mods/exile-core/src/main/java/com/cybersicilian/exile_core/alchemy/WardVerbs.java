package com.cybersicilian.exile_core.alchemy;

import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Brews that ward a drinker against named mob effects (#1473): an effect whose roster entry lists {@code wards}
 * clears those effects when it is drunk and keeps them off while it lasts. The Monster Expansion organs' remedies use
 * it (the Stillear draught against a roar's daze, Flareward and Frostward against the veins, Stoneskin against the
 * stun), and any later brew can name any mob effect by id; an id whose mod is absent wards nothing.
 */
public final class WardVerbs {
    /** How often, in ticks, a warded drinker is swept clear of an effect it already had when it drank. */
    static final int SWEEP_TICKS = 10;

    @SubscribeEvent
    public void onEffect(MobEffectEvent.Applicable e) {
        if (e.getEntity() instanceof ServerPlayer p && warded(p, e.getEffectInstance().getEffect())) {
            e.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
        }
    }

    @SubscribeEvent
    public void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % SWEEP_TICKS != 0) return;
        for (MobEffectInstance fx : List.copyOf(p.getActiveEffects())) {
            if (warded(p, fx.getEffect())) p.removeEffect(fx.getEffect());
        }
    }

    /** Whether a brew active on {@code p} wards {@code fx}. */
    static boolean warded(ServerPlayer p, Holder<MobEffect> fx) {
        for (AlchemyTables.EffectSpec spec : AlchemyTables.warding()) {
            if (AlchemyEffects.level(p, spec.id()) <= 0) continue;
            for (String id : spec.wards()) {
                ResourceLocation rl = ResourceLocation.tryParse(id);
                if (rl != null && fx.is(rl)) return true;
            }
        }
        return false;
    }
}

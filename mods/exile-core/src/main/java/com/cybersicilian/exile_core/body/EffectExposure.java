package com.cybersicilian.exile_core.body;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.body.ExposureTable.Source;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Another mod's status effect that the body's exposure stands in for (#2953), so the pack has one status per hazard.
 * An effect in {@link #REDIRECTED} is never applied to a player, on either side (the tag is synced, so a mod that adds
 * the effect on the client for its looks is stopped there too), and never shows. On the server, each {@code effect}
 * exposure source ({@link ExposureTable}) whose {@code effects} tag holds it doses its sickness each second, by the
 * effect's level, for as long as the effect would have lasted. Alex's Caves' Irradiated is the first: its uranium,
 * waste, nukes, radgill, raygun and Tremorzilla dose radiation sickness ({@code exile/exposure/alexscaves.json}).
 * Whatever removes that one effect (a Raycat, a cure) ends the dose still to come; what was taken stays. Death ends it,
 * as it ends effects; a server restart forgets the dose still to come.
 */
public final class EffectExposure {
    /** Effects never applied to a player: the body's exposure stands in for them. */
    public static final TagKey<MobEffect> REDIRECTED = TagKey.create(Registries.MOB_EFFECT,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "exposure/redirected"));

    /** A stopped effect's dose still to come: until this game time, at this level (amplifier + 1). */
    private record Dose(long until, int level) {}

    private static final Map<UUID, Map<Holder<MobEffect>, Dose>> DOSES = new ConcurrentHashMap<>();

    @SubscribeEvent
    public void onApplicable(MobEffectEvent.Applicable e) {
        MobEffectInstance inst = e.getEffectInstance();
        if (inst == null || !(e.getEntity() instanceof Player player) || !inst.getEffect().is(REDIRECTED)) return;
        e.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
        if (player instanceof ServerPlayer sp) take(sp, inst);
    }

    @SubscribeEvent
    public void onRemove(MobEffectEvent.Remove e) {
        if (!(e.getEntity() instanceof ServerPlayer player)) return;
        Map<Holder<MobEffect>, Dose> doses = DOSES.get(player.getUUID());
        if (doses != null) doses.remove(e.getEffect());
    }

    @SubscribeEvent
    public void onRespawn(PlayerEvent.PlayerRespawnEvent e) {
        if (!e.isEndConquered()) DOSES.remove(e.getEntity().getUUID());
    }

    /**
     * Records a stopped effect: a longer or stronger one stretches the dose to come, as reapplying an effect does. Mods
     * that re-roll an effect while the entity lacks it (Alex's Caves' radioactive items) refresh it, never stack it.
     */
    private static void take(ServerPlayer player, MobEffectInstance inst) {
        long now = player.level().getGameTime();
        long until = inst.isInfiniteDuration() ? Long.MAX_VALUE : now + inst.getDuration();
        Dose dose = new Dose(until, inst.getAmplifier() + 1);
        DOSES.computeIfAbsent(player.getUUID(), k -> new ConcurrentHashMap<>()).merge(inst.getEffect(), dose,
                (a, b) -> new Dose(Math.max(a.until(), b.until()), Math.max(a.level(), b.level())));
    }

    /** The highest level of {@code s}'s effects still dosing the player (0 for none), dropping those run out. */
    static int levels(ServerPlayer player, Source s) {
        Map<Holder<MobEffect>, Dose> doses = DOSES.get(player.getUUID());
        if (doses == null || doses.isEmpty()) return 0;
        long now = player.level().getGameTime();
        doses.values().removeIf(d -> d.until() <= now);
        int level = 0;
        for (Map.Entry<Holder<MobEffect>, Dose> e : doses.entrySet())
            if (e.getKey().is(s.effects())) level = Math.max(level, e.getValue().level());
        return level;
    }
}

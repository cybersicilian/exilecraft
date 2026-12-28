package com.cybersicilian.exile_core.world.weather;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile.rules.weather.Exposure;
import com.cybersicilian.exile.rules.weather.Forecast;
import com.cybersicilian.exile.rules.weather.Storm;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.alchemy.AlchemistCauldronBlock;
import com.cybersicilian.exile_core.food.TableEffects;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The weather's hazards, wired to the game: wildfire from lightning on dry land ({@link Wildfires}), flash floods
 * ({@link Floods}), whiteouts that chill or scour a player caught in the open, and the forecast that warns a player
 * with the Weatherwise feat or the Fisher background of a storm on its way. All of it reads {@link Sky}, so the
 * weather engine decides where the storms are and Core decides what they do. Numbers: {@link WeatherTable}.
 */
public final class WeatherHazards {
    /** A worn head item here keeps a sandstorm's grit off your face. */
    public static final TagKey<Item> FACE_COVERING =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "face_covering"));
    public static final ResourceKey<DamageType> SANDSTORM =
            ResourceKey.create(Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "sandstorm"));
    static final String WEATHERWISE = "weatherwise";
    /** Storms a player was already warned of, newest last; bounded. */
    private static final Map<UUID, Set<Long>> WARNED = new HashMap<>();
    /** Each player's frost cap from the last whiteout check; applied every tick. */
    private static final Map<UUID, Integer> FROST = new HashMap<>();

    private WeatherHazards() {}

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterGameTestsEvent e) -> e.register(WeatherGameTest.class));
        IEventBus game = NeoForge.EVENT_BUS;
        game.addListener((AddReloadListenerEvent e) -> e.addListener(WeatherTable.INSTANCE));
        game.addListener(WeatherHazards::onLevelTick);
        game.addListener(WeatherHazards::onPlayerTick);
        game.addListener(WeatherHazards::onJoin);
        StormSleep.init(game);
        SkyHooks.init(game);
        game.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> forget(e.getEntity().getUUID()));
        game.addListener((LevelEvent.Unload e) -> {
            if (e.getLevel() instanceof ServerLevel l) Wildfires.clear(l);
        });
    }

    private static void onLevelTick(LevelTickEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel level)) return;
        if (level.getGameTime() % 100 == 0) Wildfires.sampleRain(level);
        Wildfires.tick(level);
        Floods.tick(level);
    }

    /** Vanilla lightning (the engine's own lightning is hooked by its compat) may light a wildfire. */
    private static void onJoin(EntityJoinLevelEvent e) {
        if (e.getEntity() instanceof LightningBolt bolt && e.getLevel() instanceof ServerLevel level && !e.loadedFromDisk()) {
            Wildfires.strike(level, bolt.blockPosition());
        }
    }

    private static void onPlayerTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.isSpectator() || p.isCreative()) return;
        WeatherTable.Rules rules = WeatherTable.rules();
        long t = p.level().getGameTime() + p.getId();
        if (rules.exposureOn() && t % 20 == 0) whiteout(p, rules.exposure());
        Integer cap = FROST.get(p.getUUID());
        // Vanilla thaws two frozen ticks a tick out of powder snow; three back is a net gain of one, to the cap.
        if (cap != null && cap > 0 && p.getTicksFrozen() < cap) p.setTicksFrozen(Math.min(cap, p.getTicksFrozen() + 3));
        if (rules.forecast().enabled() && t % rules.forecast().checkTicks() == 0) forecast(p, rules.forecast());
    }

    /** Once a second: a whiteout over the player sets their frost cap, or scours them. */
    static void whiteout(ServerPlayer p, Exposure.Config c) {
        ServerLevel level = p.serverLevel();
        BlockPos at = p.blockPosition();
        Storm s = Sky.whiteoutAt(level, at);
        boolean openSky = level.canSeeSky(at.above());
        Exposure.Hazard h = s == null ? Exposure.Hazard.NONE : Exposure.hazard(c, s.kind(), s.intensity(), openSky);
        // A practiced traveller can wait out a whiteout, but must stay crouched to keep the shelter.
        if (h != Exposure.Hazard.NONE && p.isCrouching() && forecasts(p)) h = Exposure.Hazard.NONE;
        FROST.put(p.getUUID(), h == Exposure.Hazard.CHILL ? (int) Math.min(Exposure.FULLY_FROZEN, Exposure.frostCap(c, s.intensity(), warm(p))
                * com.cybersicilian.exile_core.resist.Resistances.lands(p, com.cybersicilian.exile.rules.resist.Resist.COLD)) : 0);
        if (h == Exposure.Hazard.SCOUR && level.getGameTime() % c.scourTicks() < 20) scour(p, c);
    }

    /** Warm clothing (vanilla's freeze-immune wearables), a Warm Belly dish, a fire within three blocks, or no bodily needs. */
    static boolean warm(ServerPlayer p) {
        if (!p.canFreeze() || TableEffects.has(p, TableEffects.WARM_BELLY)) return true;
        if (com.cybersicilian.exile_core.body.Needs.off(p)) return true;   // no bodily needs: the cold doesn't bite
        for (BlockPos q : BlockPos.betweenClosed(p.blockPosition().offset(-3, -1, -3), p.blockPosition().offset(3, 2, 3))) {
            if (p.level().getBlockState(q).is(AlchemistCauldronBlock.HEAT_SOURCES)) return true;
        }
        return false;
    }

    /** Grit: worn armour wears, and a bare face is cut. */
    static void scour(ServerPlayer p, Exposure.Config c) {
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot.getType() != EquipmentSlot.Type.HUMANOID_ARMOR) continue;
            ItemStack worn = p.getItemBySlot(slot);
            if (!worn.isEmpty() && worn.isDamageableItem() && c.armourWear() > 0) worn.hurtAndBreak(c.armourWear(), p, slot);
        }
        if (!p.getItemBySlot(EquipmentSlot.HEAD).is(FACE_COVERING) && c.scourDamage() > 0) {
            DamageSource grit = new DamageSource(p.level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                    .getHolderOrThrow(SANDSTORM));
            p.hurt(grit, c.scourDamage());
        }
    }

    /** Whether the player reads the weather ahead. */
    static boolean forecasts(ServerPlayer p) {
        return ExileSkills.hasFeat(p, WEATHERWISE);
    }

    /** Warns the player once of the worst storm on its way to them, if they read the weather. */
    static void forecast(ServerPlayer p, WeatherTable.ForecastRules rules) {
        if (!forecasts(p)) return;
        BlockPos at = p.blockPosition();
        Optional<Forecast.Warning> w = Forecast.next(Sky.storms(p.level(), at, 2048), p.getX(), p.getZ(), rules.horizonTicks());
        if (w.isEmpty()) return;
        Set<Long> warned = WARNED.computeIfAbsent(p.getUUID(), k -> new LinkedHashSet<>());
        if (!warned.add(w.get().storm().id())) return;
        if (warned.size() > 32) warned.remove(warned.iterator().next());
        Forecast.Warning warning = w.get();
        double angle = Math.toRadians(warning.from().ordinal() * 45.0);
        BlockPos direction = at.offset((int) Math.round(Math.sin(angle) * 4), 2, (int) Math.round(-Math.cos(angle) * 4));
        Cue.mark(p, direction);
        Cue.glance(p, direction, Cue.Gauge.TIME, 1.0 - Math.min(1.0, warning.etaTicks() / (double) rules.horizonTicks()));
    }

    /** "You feel a tornado building to the west, before long." */
    static Component warning(Forecast.Warning w) {
        String kind = w.storm().kind().name().toLowerCase(java.util.Locale.ROOT);
        String from = w.from().name().toLowerCase(java.util.Locale.ROOT);
        String when = w.when().name().toLowerCase(java.util.Locale.ROOT);
        return Component.translatable("exile_core.weather.forecast",
                Component.translatable("exile_core.weather.kind." + kind),
                Component.translatable("exile_core.weather.from." + from),
                Component.translatable("exile_core.weather.when." + when));
    }

    /** The frost cap the last whiteout check set on this player (0: none). */
    static int frostCap(ServerPlayer p) { return FROST.getOrDefault(p.getUUID(), 0); }

    static void forget(UUID id) {
        WARNED.remove(id);
        FROST.remove(id);
    }
}

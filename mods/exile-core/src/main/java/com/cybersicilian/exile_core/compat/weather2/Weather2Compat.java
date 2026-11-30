package com.cybersicilian.exile_core.compat.weather2;

import com.cybersicilian.exile.rules.weather.TornadoCaps;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.world.weather.Sky;
import com.cybersicilian.exile_core.world.weather.WeatherEvents;
import com.cybersicilian.exile_core.world.weather.WeatherTable;
import com.cybersicilian.exile_core.world.weather.Wildfires;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import weather2.weathersystem.WeatherManagerServer;
import weather2.weathersystem.storm.LightningBoltWeatherNew;
import weather2.weathersystem.storm.StormObject;
import weather2.weathersystem.storm.WeatherObject;

/**
 * Weather, Storms &amp; Tornadoes in the pack (docs/weather.md): it is the {@link Sky}, its lightning can light a
 * wildfire, and its funnels are held to the strength their ring allows ({@link TornadoCaps}): no funnel grows past
 * the cap where it stands, and one that drifts inward weakens a stage at a time. Loaded only when WS&amp;T is.
 */
public final class Weather2Compat {
    /** Ticks between tornado-cap passes. */
    static final int CAP_TICKS = 20;

    private Weather2Compat() {}

    /** Called from {@code ExileCompat} when WS&amp;T is loaded. */
    public static void init(IEventBus modBus, IEventBus game) {
        modBus.addListener((RegisterGameTestsEvent e) -> e.register(Weather2GameTest.class));
        Sky.install(new Weather2Sky());
        game.addListener(Weather2Compat::onLevelTick);
        game.addListener(Weather2Compat::onJoin);
        ExileCore.LOGGER.info("Exile Core: Weather, Storms & Tornadoes is the weather engine");
    }

    private static void onLevelTick(LevelTickEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel level) || level.getGameTime() % CAP_TICKS != 0) return;
        WeatherManagerServer wm = Weather2Sky.manager(level);
        if (wm == null) return;
        capFunnels(wm);
        touchdowns(level, wm);
    }

    /** Every funnel on the ground is heard once a pass, at the ground under it, with its F scale. */
    static void touchdowns(ServerLevel level, WeatherManagerServer wm) {
        for (WeatherObject wo : wm.getStormObjects()) {
            if (!(wo instanceof StormObject so) || so.isDead || so.pos == null) continue;
            if (so.levelCurIntensityStage < Weather2Sky.FUNNEL_STAGE || so.stormType == StormObject.TYPE_WATER) continue;
            int x = (int) Math.floor(so.pos.x), z = (int) Math.floor(so.pos.z);
            if (!level.hasChunkAt(new BlockPos(x, 0, z))) continue;
            BlockPos ground = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z));
            WeatherEvents.fire(WeatherEvents.Kind.TORNADO, level, ground, so.levelCurIntensityStage - Weather2Sky.FUNNEL_STAGE, so.ID);
        }
    }

    /** Holds every storm's funnel to its ring's cap; returns how many were held back this pass. */
    static int capFunnels(WeatherManagerServer wm) {
        int held = 0;
        for (WeatherObject wo : wm.getStormObjects()) {
            if (!(wo instanceof StormObject so) || so.isDead || so.pos == null) continue;
            int maxStage = Weather2Sky.FUNNEL_STAGE + TornadoCaps.cap(WeatherTable.rules().tornadoCaps(), so.pos.x, so.pos.z);
            if (so.levelStormIntensityMax > maxStage) so.levelStormIntensityMax = maxStage;
            if (so.levelCurIntensityStage > maxStage) {
                so.stagePrev();
                held++;
            }
        }
        return held;
    }

    private static void onJoin(EntityJoinLevelEvent e) {
        if (e.getEntity() instanceof LightningBoltWeatherNew bolt && e.getLevel() instanceof ServerLevel level && !e.loadedFromDisk()) {
            Wildfires.strike(level, bolt.blockPosition());
        }
    }
}

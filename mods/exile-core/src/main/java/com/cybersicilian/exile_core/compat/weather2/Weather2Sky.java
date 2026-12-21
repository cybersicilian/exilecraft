package com.cybersicilian.exile_core.compat.weather2;

import com.cybersicilian.exile.rules.weather.Storm;
import com.cybersicilian.exile_core.world.weather.Sky;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import weather2.ServerTickHandler;
import weather2.config.ConfigStorm;
import weather2.util.WindReader;
import weather2.weathersystem.WeatherManagerServer;
import weather2.weathersystem.storm.StormObject;
import weather2.weathersystem.storm.WeatherObject;
import weather2.weathersystem.storm.WeatherObjectParticleStorm;

/**
 * Weather, Storms &amp; Tornadoes as the pack's {@link Sky}: its storm fronts, funnels and particle storms become
 * {@link Storm}s, its regional precipitation answers "is it raining here", and its wind is the wind. Server side only;
 * on a client level it answers as clear and still, {@link #breeze} apart (Core's weather rules all run on the server).
 */
final class Weather2Sky implements Sky.Source {
    /** WS&amp;T's stage numbers: 0 rain, 1 thunder, 2 high wind, 3 hail, 4 to 9 F0 to F5 (C0 to C5 over water). */
    static final int FUNNEL_STAGE = 4;

    /**
     * A raining storm front is over this column. Not WS&amp;T's own {@code isPrecipitatingAt}: it measures from the
     * cloud layer in 3D, so ground well below the clouds (a valley, the flat test world) stays dry under a storm, and
     * it casts every weather object to a storm front, which throws once a sand or snow storm exists (#510).
     */
    @Override
    public boolean precipitating(Level level, BlockPos pos) {
        WeatherManagerServer wm = manager(level);
        if (wm == null) return false;
        for (WeatherObject wo : wm.getStormObjects()) {
            if (wo instanceof StormObject so && rainsOn(so, pos)) return true;
        }
        return false;
    }

    private static boolean rainsOn(StormObject so, BlockPos pos) {
        if (so.isDead || so.pos == null || !so.isPrecipitating()) return false;
        double dx = so.pos.x - (pos.getX() + 0.5), dz = so.pos.z - (pos.getZ() + 0.5);
        return dx * dx + dz * dz < (double) so.size * so.size;
    }

    @Override
    public Vec3 wind(Level level, BlockPos pos) {
        WeatherManagerServer wm = manager(level);
        if (wm == null || wm.getWindManager() == null) return Vec3.ZERO;
        // Positional speed samples distant terrain and can synchronously generate chunks on the server tick (#3448).
        // Use Weather2's global/gust/event speed and the same angle convention as getWindForce instead.
        var wind = wm.getWindManager();
        double speed = wind.getWindSpeed();
        double angle = Math.toRadians(wind.getWindAngle(null));
        return new Vec3(-Math.sin(angle) * speed, 0, Math.cos(angle) * speed);
    }

    /** WS&amp;T keeps a wind on the client as well, gusts and storms in it. */
    @Override
    public double breeze(Level level, BlockPos pos) { return WindReader.getWindSpeed(level, pos); }

    @Override
    public List<Storm> storms(Level level, BlockPos pos, double radius) {
        WeatherManagerServer wm = manager(level);
        if (wm == null) return List.of();
        List<Storm> out = new ArrayList<>();
        for (WeatherObject wo : wm.getStormObjects()) {
            if (wo.isDead || wo.pos == null) continue;
            double dx = wo.pos.x - pos.getX(), dz = wo.pos.z - pos.getZ(), reach = radius + wo.size;
            if (dx * dx + dz * dz > reach * reach) continue;
            Storm s = toStorm(wo);
            if (s != null) out.add(s);
        }
        return out;
    }

    /** One WS&amp;T weather object as a storm, or null for kinds the rules don't use. */
    static Storm toStorm(WeatherObject wo) {
        Vec3 m = wo.motion == null ? Vec3.ZERO : wo.motion;
        if (wo instanceof StormObject so) {
            int stage = so.levelCurIntensityStage;
            Storm.Kind kind;
            int f = -1;
            if (stage >= FUNNEL_STAGE) {
                kind = so.stormType == StormObject.TYPE_WATER ? Storm.Kind.CYCLONE : Storm.Kind.TORNADO;
                f = stage - FUNNEL_STAGE;
            } else if (stage >= StormObject.STATE_HAIL) kind = Storm.Kind.HAIL;
            else if (stage >= StormObject.STATE_HIGHWIND) kind = Storm.Kind.HIGH_WIND;
            else if (stage >= StormObject.STATE_THUNDER) kind = Storm.Kind.THUNDER;
            else kind = Storm.Kind.RAIN;
            return new Storm(so.ID, kind, f, so.pos.x, so.pos.z, so.size, m.x, m.z, so.isPrecipitating(), 1.0);
        }
        if (wo instanceof WeatherObjectParticleStorm ps) {
            boolean snow = ps.getType() == WeatherObjectParticleStorm.StormType.SNOWSTORM;
            return new Storm(ps.ID, snow ? Storm.Kind.SNOWSTORM : Storm.Kind.SANDSTORM, -1, ps.pos.x, ps.pos.z,
                    ps.getSize(), m.x, m.z, snow, Math.max(0, Math.min(1, ps.getIntensity())));
        }
        return null;
    }

    @Override
    public void summonThunder(ServerLevel level, BlockPos pos) {
        WeatherManagerServer wm = manager(level);
        if (wm == null) return;
        Player near = level.getNearestPlayer(pos.getX(), pos.getY(), pos.getZ(), 256, false);
        // As WS&T's own "/weather2 summon storm_lightning" does it.
        StormObject so = new StormObject(wm);
        so.setupStorm(near);
        so.initPositions(new Vec3(pos.getX() + 0.5, StormObject.layers.get(so.layer), pos.getZ() + 0.5));
        so.initRealStorm(null, null);
        so.levelCurIntensityStage = StormObject.STATE_THUNDER;
        so.levelStormIntensityMax = StormObject.STATE_THUNDER;
        so.setPrecipitating(true);
        wm.addStormObject(so);
        wm.syncStormNew(so);
    }

    /**
     * A front rains while it holds water: WS&amp;T spends a little every rate step and stops the rain at none. So the rain
     * already overhead is given {@code ticks} more water, and under a dry sky a new plain rain front comes with that much.
     */
    @Override
    public void summonRain(ServerLevel level, BlockPos pos, int ticks) {
        WeatherManagerServer wm = manager(level);
        if (wm == null) return;
        int water = Math.max(1, ticks / Math.max(1, ConfigStorm.Storm_AllTypes_TickRateDelay) * ConfigStorm.Storm_Rain_WaterSpendRate);
        for (WeatherObject wo : wm.getStormObjects()) {
            if (wo instanceof StormObject so && rainsOn(so, pos)) {
                so.levelWater += water;
                return;
            }
        }
        StormObject so = new StormObject(wm);
        so.setupStorm(level.getNearestPlayer(pos.getX(), pos.getY(), pos.getZ(), 256, false));
        so.initPositions(new Vec3(pos.getX() + 0.5, StormObject.layers.get(so.layer), pos.getZ() + 0.5));
        so.levelCurIntensityStage = StormObject.STATE_NORMAL;
        so.levelStormIntensityMax = StormObject.STATE_NORMAL;
        so.levelWater = water;
        so.setPrecipitating(true);
        wm.addStormObject(so);
        wm.syncStormNew(so);
    }

    @Override
    public void clearStorms(ServerLevel level, BlockPos pos) {
        WeatherManagerServer wm = manager(level);
        if (wm == null) return;
        for (WeatherObject wo : new ArrayList<>(wm.getStormObjects())) {
            if (wo.pos == null) continue;
            double dx = wo.pos.x - pos.getX(), dz = wo.pos.z - pos.getZ();
            if (dx * dx + dz * dz <= (double) wo.size * wo.size) wm.removeWeatherObjectAndSync(wo);
        }
    }

    static WeatherManagerServer manager(Level level) {
        return level instanceof ServerLevel s ? ServerTickHandler.getWeatherManagerFor(s) : null;
    }
}

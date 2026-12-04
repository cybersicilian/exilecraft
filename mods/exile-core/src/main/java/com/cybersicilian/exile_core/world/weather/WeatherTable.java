package com.cybersicilian.exile_core.world.weather;

import com.cybersicilian.exile.rules.weather.Exposure;
import com.cybersicilian.exile.rules.weather.Flood;
import com.cybersicilian.exile.rules.weather.TornadoCaps;
import com.cybersicilian.exile.rules.weather.Wildfire;
import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;

/**
 * The weather hazards' numbers, from {@code data/<ns>/exile/weather/*.json} (files merge in id order; a later file's
 * keys win). Every section and key is optional; the defaults are the rules' own ({@code libs/exile-rules} weather):
 * <pre>{ "tornado_caps": [ { "within": 1200, "max_f": 0 }, ... ],
 *   "wildfire": { "enabled": true, "dry_days": 3, "min_temperature": 0.5, "max_downfall": 0.8, "step_ticks": 40,
 *                 "life_steps": 90, "ignitions_per_step": 6, "reach": 4, "starved_steps": 4, "max_fronts": 4 },
 *   "flood": { "enabled": true, "cell_size": 48, "soak_ticks_per_rise": 2400, "max_rise": 2, "max_blocks": 1500,
 *              "recede_ticks": 3000, "dry_rate": 0.25 },
 *   "exposure": { "enabled": true, "min_intensity": 0.3, "harm_intensity": 0.8, "scour_ticks": 60, "scour_damage": 1,
 *                 "armour_wear": 1 },
 *   "forecast": { "enabled": true, "horizon_ticks": 24000, "check_ticks": 200 } }</pre>
 * A {@code tornado_caps} list replaces the whole list. With no file the defaults hold.
 */
public final class WeatherTable extends SimpleJsonResourceReloadListener {
    public static final WeatherTable INSTANCE = new WeatherTable();

    /** The forecast's settings: who gets warned is the Weatherwise feat and the Fisher background. */
    public record ForecastRules(boolean enabled, long horizonTicks, int checkTicks) {
        public static final ForecastRules DEFAULT = new ForecastRules(true, 24_000, 200);
    }

    /** One loaded table. */
    public record Rules(List<TornadoCaps.Band> tornadoCaps, boolean wildfireOn, Wildfire.Config wildfire,
            boolean floodOn, Flood.Config flood, boolean exposureOn, Exposure.Config exposure, ForecastRules forecast) {
        public static final Rules DEFAULT = new Rules(TornadoCaps.DEFAULT, true, Wildfire.Config.DEFAULT, true,
                Flood.Config.DEFAULT, true, Exposure.Config.DEFAULT, ForecastRules.DEFAULT);
    }

    private volatile Rules rules = Rules.DEFAULT;

    private WeatherTable() { super(new Gson(), "exile/weather"); }

    public static Rules rules() { return INSTANCE.rules; }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        Rules r = Rules.DEFAULT;
        for (Map.Entry<ResourceLocation, JsonElement> file : new TreeMap<>(files).entrySet()) {
            try {
                r = merge(r, file.getValue().getAsJsonObject());
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.error("Bad weather file {}: {}", file.getKey(), ex.getMessage());
            }
        }
        rules = r;
        ExileCore.LOGGER.info("Exile Core: weather hazards, wildfire {}, flood {}, exposure {}, forecast {}, {} tornado bands",
                r.wildfireOn(), r.floodOn(), r.exposureOn(), r.forecast().enabled(), r.tornadoCaps().size());
    }

    static Rules merge(Rules r, JsonObject root) {
        List<TornadoCaps.Band> caps = r.tornadoCaps();
        if (root.has("tornado_caps")) {
            caps = new ArrayList<>();
            for (JsonElement e : GsonHelper.getAsJsonArray(root, "tornado_caps")) {
                JsonObject b = e.getAsJsonObject();
                caps.add(new TornadoCaps.Band(GsonHelper.getAsInt(b, "within"), GsonHelper.getAsInt(b, "max_f")));
            }
            caps = List.copyOf(caps);
        }
        boolean fireOn = r.wildfireOn(), floodOn = r.floodOn(), expOn = r.exposureOn();
        Wildfire.Config w = r.wildfire();
        if (root.has("wildfire")) {
            JsonObject o = GsonHelper.getAsJsonObject(root, "wildfire");
            fireOn = GsonHelper.getAsBoolean(o, "enabled", fireOn);
            w = new Wildfire.Config(GsonHelper.getAsDouble(o, "dry_days", w.dryDays()),
                    GsonHelper.getAsDouble(o, "min_temperature", w.minTemperature()),
                    GsonHelper.getAsDouble(o, "max_downfall", w.maxDownfall()),
                    Math.max(1, GsonHelper.getAsInt(o, "step_ticks", w.stepTicks())),
                    GsonHelper.getAsInt(o, "life_steps", w.lifeSteps()),
                    GsonHelper.getAsInt(o, "ignitions_per_step", w.ignitionsPerStep()),
                    Math.max(1, GsonHelper.getAsInt(o, "reach", w.reach())),
                    GsonHelper.getAsInt(o, "starved_steps", w.starvedSteps()),
                    GsonHelper.getAsInt(o, "max_fronts", w.maxFronts()));
        }
        Flood.Config f = r.flood();
        if (root.has("flood")) {
            JsonObject o = GsonHelper.getAsJsonObject(root, "flood");
            floodOn = GsonHelper.getAsBoolean(o, "enabled", floodOn);
            f = new Flood.Config(Math.max(8, GsonHelper.getAsInt(o, "cell_size", f.cellSize())),
                    Math.max(1, GsonHelper.getAsInt(o, "soak_ticks_per_rise", f.soakTicksPerRise())),
                    GsonHelper.getAsInt(o, "max_rise", f.maxRise()),
                    GsonHelper.getAsInt(o, "max_blocks", f.maxBlocks()),
                    GsonHelper.getAsInt(o, "recede_ticks", f.recedeTicks()),
                    GsonHelper.getAsDouble(o, "dry_rate", f.dryRate()));
        }
        Exposure.Config x = r.exposure();
        if (root.has("exposure")) {
            JsonObject o = GsonHelper.getAsJsonObject(root, "exposure");
            expOn = GsonHelper.getAsBoolean(o, "enabled", expOn);
            x = new Exposure.Config(GsonHelper.getAsDouble(o, "min_intensity", x.minIntensity()),
                    GsonHelper.getAsDouble(o, "harm_intensity", x.harmIntensity()),
                    Math.max(1, GsonHelper.getAsInt(o, "scour_ticks", x.scourTicks())),
                    GsonHelper.getAsFloat(o, "scour_damage", x.scourDamage()),
                    GsonHelper.getAsInt(o, "armour_wear", x.armourWear()));
        }
        ForecastRules fc = r.forecast();
        if (root.has("forecast")) {
            JsonObject o = GsonHelper.getAsJsonObject(root, "forecast");
            fc = new ForecastRules(GsonHelper.getAsBoolean(o, "enabled", fc.enabled()),
                    GsonHelper.getAsLong(o, "horizon_ticks", fc.horizonTicks()),
                    Math.max(20, GsonHelper.getAsInt(o, "check_ticks", fc.checkTicks())));
        }
        return new Rules(caps, fireOn, w, floodOn, f, expOn, x, fc);
    }
}

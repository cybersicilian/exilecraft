package com.cybersicilian.exile_core.world;

import com.cybersicilian.exile.rules.Pace;
import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;

/**
 * The world's pace ({@link Pace}, docs/pacing.md), from {@code data/<ns>/exile/pace/*.json}:
 * <pre>{ "crop_growth": 0.333, "calorie_burn": 0.5, "shelf_life": 3.0 }</pre>
 * Later files override earlier keys; with no file {@link Pace#DEFAULTS} holds. Read by the crop hook
 * ({@link FieldWater}), the calorie burn and the food stamps.
 */
public final class PaceTable extends SimpleJsonResourceReloadListener {
    public static final PaceTable INSTANCE = new PaceTable();

    private volatile Pace pace = Pace.DEFAULTS;

    private PaceTable() { super(new Gson(), "exile/pace"); }

    /** The pace in force. */
    public Pace pace() { return pace; }

    /** The pace in force, as a static shortcut for hooks. */
    public static Pace current() { return INSTANCE.pace; }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        Pace p = Pace.DEFAULTS;
        for (Map.Entry<ResourceLocation, JsonElement> file : files.entrySet()) {
            try {
                JsonObject o = file.getValue().getAsJsonObject();
                p = new Pace(GsonHelper.getAsDouble(o, "crop_growth", p.cropGrowth()),
                        GsonHelper.getAsDouble(o, "calorie_burn", p.calorieBurn()),
                        GsonHelper.getAsDouble(o, "shelf_life", p.shelfLife()));
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.error("Bad pace file {}: {}", file.getKey(), ex.getMessage());
            }
        }
        pace = p;
        ExileCore.LOGGER.info("Exile Core: pace, crops x{}, calorie burn x{}, shelf life x{}",
                p.cropGrowth(), p.calorieBurn(), p.shelfLife());
    }
}

package com.cybersicilian.exile_core.mine;

import com.cybersicilian.exile.rules.world.MineAir.Rules;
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
 * The deep mine's tunables (#321) from {@code data/<ns>/exile/deep_mine/*.json}: the depth line, what a seam and the
 * deep rock let out, the half-life, the thresholds of the flame, the canary and the Davy lamp, and the cave-in's span
 * and odds. Each file may set any of the {@link Rules} fields by their snake_case names; later files override earlier
 * ones field by field, and a missing field keeps {@link Rules#DEFAULT}'s. Which blocks are seams, flames, props, fans
 * and roofs is in the block tags {@link DeepMine} names.
 */
public final class MineAirData extends SimpleJsonResourceReloadListener {
    public static final MineAirData INSTANCE = new MineAirData();

    private volatile Rules rules = Rules.DEFAULT;

    private MineAirData() { super(new Gson(), "exile/deep_mine"); }

    public Rules rules() { return rules; }

    /** For the GameTest: rules with the depth line moved, so a test pit at any height counts as deep or shallow. */
    static Rules withDepthLine(Rules r, int y) {
        return new Rules(y, r.seamMethane(), r.deepMethane(), r.deepBlackdamp(), r.halfLifeSeconds(), r.explodeAt(),
                r.canaryQuietAt(), r.lampBlueAt(), r.lampLowAt(), r.ventReach(), r.caveSpan(), r.caveChance(),
                r.caveChanceMax(), r.propReach());
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        Rules r = Rules.DEFAULT;
        for (Map.Entry<ResourceLocation, JsonElement> e : files.entrySet()) {
            if (!e.getValue().isJsonObject()) {
                ExileCore.LOGGER.warn("Deep mine file {} is not an object", e.getKey());
                continue;
            }
            JsonObject o = e.getValue().getAsJsonObject();
            r = new Rules(
                    GsonHelper.getAsInt(o, "depth_line", r.depthLine()),
                    GsonHelper.getAsDouble(o, "seam_methane", r.seamMethane()),
                    GsonHelper.getAsDouble(o, "deep_methane", r.deepMethane()),
                    GsonHelper.getAsDouble(o, "deep_blackdamp", r.deepBlackdamp()),
                    GsonHelper.getAsDouble(o, "half_life_seconds", r.halfLifeSeconds()),
                    GsonHelper.getAsDouble(o, "explode_at", r.explodeAt()),
                    GsonHelper.getAsDouble(o, "canary_quiet_at", r.canaryQuietAt()),
                    GsonHelper.getAsDouble(o, "lamp_blue_at", r.lampBlueAt()),
                    GsonHelper.getAsDouble(o, "lamp_low_at", r.lampLowAt()),
                    GsonHelper.getAsInt(o, "vent_reach", r.ventReach()),
                    GsonHelper.getAsInt(o, "cave_span", r.caveSpan()),
                    GsonHelper.getAsDouble(o, "cave_chance", r.caveChance()),
                    GsonHelper.getAsDouble(o, "cave_chance_max", r.caveChanceMax()),
                    GsonHelper.getAsInt(o, "prop_reach", r.propReach()));
        }
        rules = r;
    }
}

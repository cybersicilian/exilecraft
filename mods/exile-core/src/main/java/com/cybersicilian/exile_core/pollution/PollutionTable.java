package com.cybersicilian.exile_core.pollution;

import com.cybersicilian.exile.rules.world.AirEffects;
import com.cybersicilian.exile.rules.world.AirModel;
import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

/**
 * Emitters, scrubbers and the model parameters, from {@code data/<ns>/exile/pollution/*.json}:
 * <pre>{ "params": { "step_seconds": 30, "half_life_seconds": 900, "spread": 0.15, "prune": 0.01,
 *                  "clean": 20, "heavy": 400, "min_crop_growth": 0.25 },
 *   "emitters": { "minecraft:furnace": { "per_minute": 2, "when": { "lit": "true" } },
 *                 "#minecraft:campfires": { "per_minute": 0.5, "when": { "lit": "true" } },
 *                 "exile_core:scrubber": { "per_minute": -6 } } }</pre>
 * {@code per_minute} is air added to the block's chunk per minute while the block matches {@code when} (every
 * listed property must have one of the {@code |}-separated values; no {@code when} means always); negative scrubs.
 * Emitters are found among block entities, so a row only matches blocks that have one. Every key of {@code params}
 * is optional; files merge, a later row for the same key replacing an earlier one.
 */
public final class PollutionTable extends SimpleJsonResourceReloadListener {
    public static final PollutionTable INSTANCE = new PollutionTable();

    /** A row: amount per minute and the block state it needs ({@code when}), empty for always. */
    public record Row(double perMinute, Map<String, List<String>> when) {
        public boolean matches(BlockState state) {
            for (Map.Entry<String, List<String>> w : when.entrySet()) {
                boolean ok = false;
                for (Map.Entry<Property<?>, Comparable<?>> v : state.getValues().entrySet()) {
                    if (v.getKey().getName().equals(w.getKey()) && w.getValue().contains(valueName(v.getKey(), v.getValue()))) ok = true;
                }
                if (!ok) return false;
            }
            return true;
        }

        @SuppressWarnings("unchecked")
        private static <T extends Comparable<T>> String valueName(Property<T> p, Comparable<?> v) { return p.getName((T) v); }
    }

    private volatile Map<ResourceLocation, Row> byBlock = Map.of();
    private volatile List<Map.Entry<TagKey<Block>, Row>> byTag = List.of();
    private volatile AirModel.Params model = new AirModel.Params(900, 30, 0.15, 0.01);
    private volatile AirEffects effects = new AirEffects(20, 400, 0.25);

    private PollutionTable() { super(new Gson(), "exile/pollution"); }

    public AirModel.Params model() { return model; }

    public AirEffects effects() { return effects; }

    /** The row for a block state that currently counts (its {@code when} holds), or null. */
    @Nullable
    public Row rowFor(BlockState state) {
        Row r = byBlock.get(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
        if (r == null) for (Map.Entry<TagKey<Block>, Row> t : byTag) if (state.is(t.getKey())) { r = t.getValue(); break; }
        return r != null && r.matches(state) ? r : null;
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        Map<ResourceLocation, Row> blocks = new HashMap<>();
        Map<TagKey<Block>, Row> tags = new HashMap<>();
        double[] p = {model.halfLifeSeconds(), model.stepSeconds(), model.spread(), model.prune(),
                effects.clean(), effects.heavy(), effects.minCropGrowth()};
        String[] names = {"half_life_seconds", "step_seconds", "spread", "prune", "clean", "heavy", "min_crop_growth"};
        files.forEach((file, json) -> {
            try {
                JsonObject root = json.getAsJsonObject();
                if (root.has("params")) {
                    JsonObject o = GsonHelper.getAsJsonObject(root, "params");
                    for (int i = 0; i < names.length; i++) if (o.has(names[i])) p[i] = GsonHelper.getAsDouble(o, names[i]);
                }
                if (!root.has("emitters")) return;
                for (Map.Entry<String, JsonElement> e : GsonHelper.getAsJsonObject(root, "emitters").entrySet()) {
                    JsonObject o = e.getValue().getAsJsonObject();
                    Row row = new Row(GsonHelper.getAsDouble(o, "per_minute"), when(o));
                    if (e.getKey().startsWith("#")) {
                        tags.put(TagKey.create(Registries.BLOCK, ResourceLocation.parse(e.getKey().substring(1))), row);
                    } else {
                        blocks.put(ResourceLocation.parse(e.getKey()), row);
                    }
                }
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.error("Bad pollution file {}: {}", file, ex.getMessage());
            }
        });
        model = new AirModel.Params(p[0], Math.max(1, p[1]), p[2], p[3]);
        effects = new AirEffects(p[4], p[5], p[6]);
        byBlock = Map.copyOf(blocks);
        byTag = List.copyOf(new ArrayList<>(tags.entrySet()));
        ExileCore.LOGGER.info("Exile Core: {} pollution emitters and {} tags, step {} s", byBlock.size(), byTag.size(), model.stepSeconds());
    }

    private static Map<String, List<String>> when(JsonObject row) {
        Map<String, List<String>> out = new HashMap<>();
        if (!row.has("when")) return out;
        for (Map.Entry<String, JsonElement> w : GsonHelper.getAsJsonObject(row, "when").entrySet()) {
            out.put(w.getKey(), List.of(w.getValue().getAsString().split("\\|")));
        }
        return out;
    }
}

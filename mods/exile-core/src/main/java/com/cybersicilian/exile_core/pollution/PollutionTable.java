package com.cybersicilian.exile_core.pollution;

import com.cybersicilian.exile.rules.world.AirEffects;
import com.cybersicilian.exile.rules.world.AirModel;
import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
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
 *
 * <p>Land absorption (#1115): {@code "absorbers": { "#minecraft:leaves": 1.5, "minecraft:grass_block": 0.6 }} is air
 * per minute a chunk wholly of that surface takes out; a surface block with no row takes {@code absorb_default}. A
 * block id wins over a tag; among tags the first listed wins. {@code evolution_half} is the level's cumulative
 * emission at which raid evolution reaches 0.5 (exile-rules' {@code AirEvolution}).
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
    private volatile Map<ResourceLocation, Double> absorbBlock = Map.of();
    private volatile List<Map.Entry<TagKey<Block>, Double>> absorbTag = List.of();
    private volatile double absorbDefault = 0.02;
    private volatile double evolutionHalf = 20000;

    private PollutionTable() { super(new Gson(), "exile/pollution"); }

    public AirModel.Params model() { return model; }

    public AirEffects effects() { return effects; }

    /** The cumulative emission at which raid evolution reaches 0.5. */
    public double evolutionHalf() { return evolutionHalf; }

    /** Air per minute absorbed by a surface with no row, and by a chunk never sampled. */
    public double absorbDefault() { return absorbDefault; }

    /** Air per minute a chunk wholly topped by this block absorbs. */
    public double absorption(BlockState top) {
        Double r = absorbBlock.get(BuiltInRegistries.BLOCK.getKey(top.getBlock()));
        if (r == null) for (Map.Entry<TagKey<Block>, Double> t : absorbTag) if (top.is(t.getKey())) return t.getValue();
        return r != null ? r : absorbDefault;
    }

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
        Map<ResourceLocation, Double> absorbBlocks = new HashMap<>();
        Map<TagKey<Block>, Double> absorbTags = new LinkedHashMap<>();
        double[] p = {model.halfLifeSeconds(), model.stepSeconds(), model.spread(), model.prune(),
                effects.clean(), effects.heavy(), effects.minCropGrowth(), absorbDefault, evolutionHalf};
        String[] names = {"half_life_seconds", "step_seconds", "spread", "prune", "clean", "heavy", "min_crop_growth",
                "absorb_default", "evolution_half"};
        files.forEach((file, json) -> {
            try {
                JsonObject root = json.getAsJsonObject();
                if (root.has("params")) {
                    JsonObject o = GsonHelper.getAsJsonObject(root, "params");
                    for (int i = 0; i < names.length; i++) if (o.has(names[i])) p[i] = GsonHelper.getAsDouble(o, names[i]);
                }
                if (root.has("absorbers")) {
                    for (Map.Entry<String, JsonElement> e : GsonHelper.getAsJsonObject(root, "absorbers").entrySet()) {
                        double rate = Math.max(0, e.getValue().getAsDouble());
                        if (e.getKey().startsWith("#")) {
                            absorbTags.put(TagKey.create(Registries.BLOCK, ResourceLocation.parse(e.getKey().substring(1))), rate);
                        } else {
                            absorbBlocks.put(ResourceLocation.parse(e.getKey()), rate);
                        }
                    }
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
        absorbDefault = Math.max(0, p[7]);
        evolutionHalf = p[8];
        byBlock = Map.copyOf(blocks);
        byTag = List.copyOf(new ArrayList<>(tags.entrySet()));
        absorbBlock = Map.copyOf(absorbBlocks);
        absorbTag = List.copyOf(new ArrayList<>(absorbTags.entrySet()));
        ExileCore.LOGGER.info("Exile Core: {} pollution emitters and {} tags, {} absorbers, step {} s", byBlock.size(), byTag.size(),
                absorbBlock.size() + absorbTag.size(), model.stepSeconds());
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

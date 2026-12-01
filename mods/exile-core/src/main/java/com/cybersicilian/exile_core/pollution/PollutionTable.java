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
import net.neoforged.fml.ModList;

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
 *
 * <p>Withering (#1146): {@code "withers": { "minecraft:oak_leaves": "minetorio:withered_oak_leaves" }} is the block a
 * leaf turns into on top of a chunk whose pressure is at least {@code wither_pressure}; {@code wither_columns} random
 * columns a step are tried in each such chunk. A row naming a block that isn't registered is dropped, and a file whose
 * {@code "requires": ["modid"]} names a mod that isn't loaded is skipped whole, so another mod's rows wait for it.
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
    private volatile Map<Block, BlockState> withered = Map.of();
    private volatile double witherPressure = 0.5;
    private volatile int witherColumns = 4;
    private volatile double boostPerMinute = 1;

    private PollutionTable() { super(new Gson(), "exile/pollution"); }

    public AirModel.Params model() { return model; }

    public AirEffects effects() { return effects; }

    /** The cumulative emission at which raid evolution reaches 0.5. */
    public double evolutionHalf() { return evolutionHalf; }

    /**
     * Air per minute a boosted machine (drive shards, an echo core; #1116) adds for each multiple of its own draw it
     * runs over: a machine at 3.36x power with no row of its own adds {@code 2.36 * boost_per_minute}.
     */
    public double boostPerMinute() { return boostPerMinute; }

    /** Air per minute from this block entity's state and boost: its row scaled by the boost, plus the boost's own. */
    public double emitted(@Nullable Row row, double pollution) {
        return (row == null ? 0 : row.perMinute() * pollution) + boostPerMinute * Math.max(0, pollution - 1);
    }

    /** Whether any leaf withers at all (some {@code withers} row resolved). */
    public boolean withers() { return !withered.isEmpty(); }

    /** The pressure (0 to 1) at or over which a chunk's top leaves wither. */
    public double witherPressure() { return witherPressure; }

    /** Random columns tried per withering chunk and step. */
    public int witherColumns() { return witherColumns; }

    /**
     * What this block withers into, or null if it doesn't. Properties both blocks share (a leaf's distance, persistent
     * and waterlogged) carry over, so a withered crown stays put rather than decaying at once from its default state.
     */
    @Nullable
    public BlockState withered(BlockState state) {
        BlockState dead = withered.get(state.getBlock());
        if (dead == null) return null;
        for (Property<?> p : state.getProperties()) dead = copy(state, dead, p);
        return dead;
    }

    private static <T extends Comparable<T>> BlockState copy(BlockState from, BlockState to, Property<T> p) {
        return to.hasProperty(p) ? to.setValue(p, from.getValue(p)) : to;
    }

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
        Map<Block, BlockState> wither = new HashMap<>();
        double[] p = {model.halfLifeSeconds(), model.stepSeconds(), model.spread(), model.prune(),
                effects.clean(), effects.heavy(), effects.minCropGrowth(), absorbDefault, evolutionHalf, witherPressure,
                witherColumns, boostPerMinute};
        String[] names = {"half_life_seconds", "step_seconds", "spread", "prune", "clean", "heavy", "min_crop_growth",
                "absorb_default", "evolution_half", "wither_pressure", "wither_columns", "boost_per_minute"};
        files.forEach((file, json) -> {
            try {
                JsonObject root = json.getAsJsonObject();
                if (root.has("requires")) {
                    for (JsonElement mod : GsonHelper.getAsJsonArray(root, "requires")) {
                        if (!ModList.get().isLoaded(mod.getAsString())) return;
                    }
                }
                if (root.has("withers")) {
                    for (Map.Entry<String, JsonElement> e : GsonHelper.getAsJsonObject(root, "withers").entrySet()) {
                        var from = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(e.getKey()));
                        var to = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(e.getValue().getAsString()));
                        if (from.isPresent() && to.isPresent()) wither.put(from.get(), to.get().defaultBlockState());
                    }
                }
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
        witherPressure = p[9];
        witherColumns = (int) Math.max(0, p[10]);
        boostPerMinute = Math.max(0, p[11]);
        withered = Map.copyOf(wither);
        byBlock = Map.copyOf(blocks);
        byTag = List.copyOf(new ArrayList<>(tags.entrySet()));
        absorbBlock = Map.copyOf(absorbBlocks);
        absorbTag = List.copyOf(new ArrayList<>(absorbTags.entrySet()));
        ExileCore.LOGGER.info("Exile Core: {} pollution emitters and {} tags, {} absorbers, {} withering leaves, step {} s",
                byBlock.size(), byTag.size(), absorbBlock.size() + absorbTag.size(), withered.size(), model.stepSeconds());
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

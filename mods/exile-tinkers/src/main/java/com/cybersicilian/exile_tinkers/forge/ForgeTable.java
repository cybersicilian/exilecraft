package com.cybersicilian.exile_tinkers.forge;

import com.cybersicilian.exile.rules.HeatLevel;
import com.cybersicilian.exile.rules.forging.ForgeQuality;
import com.cybersicilian.exile.rules.forging.Profile;
import com.cybersicilian.exile.rules.knapping.PixelMask;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.act0.TinkersParts;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import org.jetbrains.annotations.Nullable;

/**
 * Forging's data, under {@code data/<ns>/exile/forging/}. Every row is data so another pack (or #52's material
 * table, once it has a runtime reader) can add metals, parts, fires and quench baths without code:
 * <ul>
 *   <li>{@code metals/<id>.json}: {@code tag} (the ingots), {@code material} (Tinkers), {@code work_temp} (°C, the
 *       lowest heat it can be worked at), {@code cold_work} (true: it can be struck cold, each cold strike counting
 *       twice as it work-hardens), {@code anvil} (the lowest anvil tier that works it), {@code treatment}
 *       ({@code work_harden}, {@code hot_work} or {@code quench}) and {@code quench_in} (the baths a quenched metal
 *       hardens in).</li>
 *   <li>{@code parts/<name>.json}: the part wheel. {@code result} (a Tinkers part), {@code ingots} (how many go in),
 *       {@code pattern} (the part's sprite, 16 rows of {@code #} and {@code .}, drawn out on the anvil pixel for
 *       pixel), {@code root} ({@code [x, y]}, where the lump is laid: a blade's tang, a head's eye),
 *       {@code order}, and optionally {@code profile} ({@link Profile}, #2912): the row is the same part drawn out
 *       to another outline, its {@code pattern} that outline. A row with none is the straight part.</li>
 *   <li>{@code heat_sources.json}: {@code sources}, each a {@code block} (id or {@code #tag}), optional {@code state}
 *       ({@code {"lit": "true"}}) and the {@code heat} rung it gives ({@link HeatLevel}).</li>
 *   <li>{@code anvils.json}: {@code anvils}, each {@code blocks} (id or {@code #tag}), its {@code tier} and the best
 *       {@code cap} grade it allows (a stone anvil tops out low). A row with {@code "tier_from_metal": true} is a metal
 *       anvil: it works any metal no harder than its own, so its tier is the {@code anvil} of the metal row whose
 *       {@code material} it is made of ({@link AnvilMetal}), and {@code tier} only when its metal has no row.</li>
 *   <li>{@code quench/<id>.json}: a bath. {@code fluid_tag} and/or {@code blocks} (a cauldron), {@code crack_chance}
 *       (a straw-hard quench cracks the part down a grade) and {@code quality_bonus} (grades, e.g. forge oil).</li>
 *   <li>{@code folds/<id>.json}: a fold ({@link Folds}). {@code metal} (a metal row) and {@code with} (ingot tags).</li>
 * </ul>
 */
public final class ForgeTable extends SimpleJsonResourceReloadListener {
    private static final Gson GSON = new Gson();

    public enum Treatment { WORK_HARDEN, HOT_WORK, QUENCH }

    public record Metal(ResourceLocation id, TagKey<Item> tag, String material, double workTemp, boolean coldWork,
                        int anvil, Treatment treatment, List<ResourceLocation> quenchIn) {
    }

    /** A part the anvil makes: its sprite's pixels ({@code pattern}), drawn out from the lump laid at {@code root}. */
    public record Part(ResourceLocation id, Item result, int ingots, PixelMask pattern, int rootX, int rootY,
                       int order, Profile profile) {
        public boolean makes(Metal metal) {
            return TinkersParts.canMake(result, metal.material());
        }
    }

    /** A block or tag match, with optional block-state property values. */
    record BlockMatch(@Nullable Block block, @Nullable TagKey<Block> tag, Map<String, String> state) {
        boolean matches(BlockState s) {
            if (block != null ? !s.is(block) : tag == null || !s.is(tag)) {
                return false;
            }
            for (Map.Entry<String, String> e : state.entrySet()) {
                Property<?> property = s.getBlock().getStateDefinition().getProperty(e.getKey());
                if (property == null || !valueName(s, property).equals(e.getValue())) {
                    return false;
                }
            }
            return true;
        }

        private static <T extends Comparable<T>> String valueName(BlockState s, Property<T> property) {
            return property.getName(s.getValue(property));
        }
    }

    public record Anvil(BlockMatch match, int tier, ForgeQuality cap, boolean tierFromMetal) {
        Anvil withTier(int t) {
            return new Anvil(match, t, cap, tierFromMetal);
        }
    }

    public record Quench(ResourceLocation id, @Nullable TagKey<Fluid> fluid, List<Block> blocks, double crackChance,
                         int qualityBonus) {
        boolean matches(BlockState state, FluidState fluidState) {
            return (fluid != null && fluidState.isSource() && fluidState.is(fluid)) || blocks.contains(state.getBlock());
        }
    }

    private record Source(BlockMatch match, HeatLevel heat) {
    }

    private static volatile List<Metal> metals = List.of();
    private static volatile List<Part> parts = List.of();
    private static volatile List<Source> sources = List.of();
    private static volatile List<Anvil> anvils = List.of();
    private static volatile List<Quench> quenches = List.of();

    public ForgeTable() {
        super(GSON, "exile/forging");
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        List<Metal> metalRows = new ArrayList<>();
        List<Part> partRows = new ArrayList<>();
        List<Source> sourceRows = new ArrayList<>();
        List<Anvil> anvilRows = new ArrayList<>();
        List<Quench> quenchRows = new ArrayList<>();
        List<Folds.Fold> foldRows = new ArrayList<>();
        for (Map.Entry<ResourceLocation, JsonElement> file : files.entrySet()) {
            ResourceLocation id = file.getKey();
            String path = id.getPath();
            try {
                JsonObject json = file.getValue().getAsJsonObject();
                if (path.startsWith("metals/")) {
                    metalRows.add(metal(id, json));
                } else if (path.startsWith("parts/")) {
                    part(id, json).ifPresent(partRows::add);
                } else if (path.startsWith("quench/")) {
                    quenchRows.add(quench(id, json));
                } else if (path.startsWith("folds/")) {
                    foldRows.add(Folds.parse(id, json));
                } else if (path.equals("heat_sources")) {
                    for (JsonElement e : json.getAsJsonArray("sources")) {
                        JsonObject row = e.getAsJsonObject();
                        HeatLevel heat = HeatLevel.byId(row.get("heat").getAsString())
                                .orElseThrow(() -> new IllegalArgumentException("unknown heat " + row.get("heat")));
                        blockMatch(row).ifPresent(m -> sourceRows.add(new Source(m, heat)));
                    }
                } else if (path.equals("anvils")) {
                    for (JsonElement e : json.getAsJsonArray("anvils")) {
                        JsonObject row = e.getAsJsonObject();
                        ForgeQuality cap = row.has("cap") ? ForgeQuality.byId(row.get("cap").getAsString())
                                .orElse(ForgeQuality.MASTERWORK) : ForgeQuality.MASTERWORK;
                        boolean byMetal = row.has("tier_from_metal") && row.get("tier_from_metal").getAsBoolean();
                        blockMatch(row).ifPresent(m -> anvilRows.add(new Anvil(m, row.get("tier").getAsInt(), cap, byMetal)));
                    }
                }
            } catch (RuntimeException e) {
                ExileTinkers.LOGGER.error("Forging: skipping {}: {}", id, e.getMessage());
            }
        }
        metalRows.sort(Comparator.comparing(m -> m.id().toString()));
        partRows.sort(Comparator.comparingInt(Part::order).thenComparing(p -> p.id().toString()));
        // Higher tiers first, so a block in two rows counts as the better anvil.
        anvilRows.sort(Comparator.comparingInt(Anvil::tier).reversed());
        metals = List.copyOf(metalRows);
        parts = List.copyOf(partRows);
        sources = List.copyOf(sourceRows);
        anvils = List.copyOf(anvilRows);
        quenches = List.copyOf(quenchRows);
        Folds.set(foldRows);
        ExileTinkers.LOGGER.info("Forging: {} metals, {} parts, {} heat sources, {} anvils, {} quench baths",
                metals.size(), parts.size(), sources.size(), anvils.size(), quenches.size());
    }

    private static Metal metal(ResourceLocation id, JsonObject json) {
        TagKey<Item> tag = TagKey.create(Registries.ITEM, ResourceLocation.parse(json.get("tag").getAsString()));
        Treatment treatment = json.has("treatment")
                ? Treatment.valueOf(json.get("treatment").getAsString().toUpperCase(java.util.Locale.ROOT))
                : Treatment.HOT_WORK;
        List<ResourceLocation> quenchIn = new ArrayList<>();
        if (json.has("quench_in")) {
            for (JsonElement e : json.getAsJsonArray("quench_in")) {
                quenchIn.add(ResourceLocation.parse(e.getAsString()));
            }
        }
        ResourceLocation rowId = ResourceLocation.fromNamespaceAndPath(id.getNamespace(),
                id.getPath().substring("metals/".length()));
        return new Metal(rowId, tag, json.get("material").getAsString(), json.get("work_temp").getAsDouble(),
                json.has("cold_work") && json.get("cold_work").getAsBoolean(),
                json.has("anvil") ? json.get("anvil").getAsInt() : 1, treatment, List.copyOf(quenchIn));
    }

    private static Optional<Part> part(ResourceLocation id, JsonObject json) {
        ResourceLocation resultId = ResourceLocation.parse(json.get("result").getAsString());
        Optional<Item> result = BuiltInRegistries.ITEM.getOptional(resultId);
        if (result.isEmpty()) {
            return Optional.empty();
        }
        List<String> rows = new ArrayList<>();
        json.getAsJsonArray("pattern").forEach(e -> rows.add(e.getAsString()));
        PixelMask pattern = PixelMask.parse(rows);
        if (pattern.isEmpty()) {
            throw new IllegalArgumentException("part " + id + " has an empty pattern");
        }
        JsonArray root = json.getAsJsonArray("root");
        Profile profile = json.has("profile") ? Profile.byId(json.get("profile").getAsString())
                .orElseThrow(() -> new IllegalArgumentException("part " + id + " names an unknown profile")) : Profile.STRAIGHT;
        return Optional.of(new Part(id, result.get(), Math.max(1, json.get("ingots").getAsInt()), pattern,
                root.get(0).getAsInt(), root.get(1).getAsInt(), json.has("order") ? json.get("order").getAsInt() : 100,
                profile));
    }

    private static Quench quench(ResourceLocation id, JsonObject json) {
        TagKey<Fluid> fluid = json.has("fluid_tag")
                ? TagKey.create(Registries.FLUID, ResourceLocation.parse(json.get("fluid_tag").getAsString())) : null;
        List<Block> blocks = new ArrayList<>();
        if (json.has("blocks")) {
            for (JsonElement e : json.getAsJsonArray("blocks")) {
                BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(e.getAsString())).ifPresent(blocks::add);
            }
        }
        ResourceLocation rowId = ResourceLocation.fromNamespaceAndPath(id.getNamespace(),
                id.getPath().substring("quench/".length()));
        return new Quench(rowId, fluid, List.copyOf(blocks),
                json.has("crack_chance") ? json.get("crack_chance").getAsDouble() : 0.0,
                json.has("quality_bonus") ? json.get("quality_bonus").getAsInt() : 0);
    }

    /** A {@code block} row field: an id (skipped when that mod is absent) or a {@code #tag}. */
    private static Optional<BlockMatch> blockMatch(JsonObject row) {
        String key = row.has("block") ? "block" : "blocks";
        String value = row.get(key).getAsString();
        Map<String, String> state = new java.util.LinkedHashMap<>();
        if (row.has("state")) {
            row.getAsJsonObject("state").entrySet().forEach(e -> state.put(e.getKey(), e.getValue().getAsString()));
        }
        if (value.startsWith("#")) {
            TagKey<Block> tag = TagKey.create(Registries.BLOCK, ResourceLocation.parse(value.substring(1)));
            return Optional.of(new BlockMatch(null, tag, Map.copyOf(state)));
        }
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(value))
                .map(b -> new BlockMatch(b, null, Map.copyOf(state)));
    }

    /** The metal a stack is: a forged part names its own, an ingot matches a row's tag. */
    public static Optional<Metal> metalFor(ItemStack stack) {
        Forged forged = stack.get(Forge.FORGED.get());
        if (forged != null) {
            return metal(forged.metal());
        }
        for (Metal m : metals) {
            if (stack.is(m.tag())) {
                return Optional.of(m);
            }
        }
        return Optional.empty();
    }

    /** Every forging metal row. */
    public static List<Metal> metals() {
        return metals;
    }

    public static Optional<Metal> metal(ResourceLocation id) {
        return metals.stream().filter(m -> m.id().equals(id)).findFirst();
    }

    /** The parts a metal can be forged into, in wheel order. */
    public static List<Part> partsFor(Metal metal) {
        return parts.stream().filter(p -> p.makes(metal)).toList();
    }

    /** The straight parts a metal can be forged into, in wheel order: what a hub or a cast picks from (#2912). */
    public static List<Part> plainPartsFor(Metal metal) {
        return parts.stream().filter(p -> !p.profile().leans() && p.makes(metal)).toList();
    }

    public static Optional<Part> part(ResourceLocation id) {
        return parts.stream().filter(p -> p.id().equals(id)).findFirst();
    }

    /**
     * The heat a block gives a piece held over it. Exile Core's {@link com.cybersicilian.exile_core.heat.Heat#at}
     * answers first (a lit Kiln Hatch, the Blast Furnace hearth by its temperature, {@code #exile_core:heat/*}
     * tags); {@code heat_sources.json} rows cover the blocks that don't know their own heat (campfires, lava, the
     * blaze burner).
     */
    public static Optional<HeatLevel> heatAt(Level level, BlockPos pos) {
        Optional<HeatLevel> heat = com.cybersicilian.exile_core.heat.Heat.at(level, pos);
        if (heat.isPresent()) {
            return heat;
        }
        BlockState state = level.getBlockState(pos);
        return sources.stream().filter(s -> s.match().matches(state)).map(Source::heat)
                .max(Comparator.naturalOrder());
    }

    public static Optional<Anvil> anvilAt(BlockState state) {
        return anvils.stream().filter(a -> a.match().matches(state)).findFirst();
    }

    /** The anvil at {@code pos}; a metal anvil at the tier of its own metal (it works no harder metal than itself). */
    public static Optional<Anvil> anvilAt(BlockGetter level, BlockPos pos) {
        return anvilAt(level.getBlockState(pos)).map(a -> a.tierFromMetal() ? a.withTier(AnvilMetal.at(level, pos)
                .flatMap(m -> metals.stream().filter(x -> x.material().equals(m)).findFirst())
                .map(Metal::anvil).orElse(a.tier())) : a);
    }

    public static Optional<Quench> quenchAt(BlockState state, FluidState fluid) {
        return quenches.stream().filter(q -> q.matches(state, fluid)).findFirst();
    }
}

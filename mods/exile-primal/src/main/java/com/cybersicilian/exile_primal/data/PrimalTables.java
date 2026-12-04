package com.cybersicilian.exile_primal.data;

import com.cybersicilian.exile_primal.ExilePrimal;
import com.cybersicilian.primal.rules.Grid;
import com.cybersicilian.primal.rules.Heat;
import com.cybersicilian.primal.rules.Sculpt;
import com.cybersicilian.primal.rules.Voxels;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Every Exile Primal table, each a folder under {@code data/<namespace>/primal/} (rows from every namespace merge; a
 * later pack's file of the same id replaces an earlier one). The tables are loaded on the server and sent to each
 * joining client ({@link TableSync}), so renderers and the recipe viewer read the same rows.
 *
 * <ul>
 *   <li>{@code surfaces}: the processes. {@code kind} {@code carve} (take material away: knapping, whittling, stone
 *       carving) or {@code sculpt} (add and take: clay forming); {@code tool}, the tool role that works it
 *       ({@code hammer}, {@code knife}, {@code chisel}; none for sculpting by hand); {@code layers}, the piece's height
 *       in voxels (1 lies flat as a stone; 8 is a whole block); {@code lay}: {@code item} (sneak-use the stock on the
 *       top of a solid block) or {@code block} (sneak-use the tool on a placed block of the stock); {@code skill}, a
 *       word passed on to the pack; {@code effort}, the work a finished piece counts for; and sounds.</li>
 *   <li>{@code stock}: what can be laid for a surface: a {@link Match}, the {@code material} its results are made of
 *       (a Tinkers material, say), the {@code display} block it is drawn with, {@code workable} false for a stock that
 *       crumbles instead, {@code voxels} per item (sculpting), and {@code uses} as a hammerstone.</li>
 *   <li>{@code patterns}: a {@code surface} (or {@code exile_primal:forging}), the shape ({@code pattern}: rows, or
 *       {@code layers}: rows per layer, bottom first), a {@link Result}, {@code order} on the wheel, optional
 *       {@code materials} it is limited to, and for forging the anvil {@code tier} and the {@code temper} wanted.</li>
 *   <li>{@code metals}: stock for the anvil: a {@link Match} of its pieces, {@code voxels} per piece (16 an ingot),
 *       the {@code material}, {@code work} (lowest working heat), {@code melt}, {@code hardens} (a steel: quench and
 *       temper), {@code cold} (strokes it takes cold before it must be annealed; 0 for none), {@code tier} (anvil and
 *       hammer it needs) and a {@code colour}.</li>
 *   <li>{@code tools}: a {@link Match}, the {@code role}, its {@code tier} and {@code uses} for stackable tools
 *       (hammerstones) that wear without vanilla durability.</li>
 *   <li>{@code fuels}: a {@link Match} and the {@code heat} (degrees) a hearth burning it reaches.</li>
 *   <li>{@code quench}: blocks a hot piece is quenched in (a {@link Match} on blocks) and the {@code medium} name.</li>
 * </ul>
 */
public final class PrimalTables {
    private PrimalTables() {
    }

    public enum Kind { CARVE, SCULPT }

    public enum Lay { ITEM, BLOCK }

    public record Sounds(ResourceLocation hit, ResourceLocation done, ResourceLocation ruin) {
    }

    public record Surface(ResourceLocation id, Kind kind, @Nullable String tool, int layers, Lay lay, String skill,
                          double effort, Sounds sounds, String particle) {
    }

    public record Stock(ResourceLocation id, ResourceLocation surface, Match match, String material, Block display,
                        boolean workable, int voxels, int uses) {
    }

    public record Pattern(ResourceLocation id, ResourceLocation surface, Voxels shape, Result result, int order,
                          List<String> materials, int tier, Heat.Temper temper) {
        /** Whether the pattern may be worked from this material (its own filter; the result filter decides later). */
        public boolean accepts(String material) {
            return materials.isEmpty() || materials.stream().anyMatch(m -> sameMaterial(m, material));
        }

        /** The single layer of a flat (knapping or forging) pattern. */
        public long flat() {
            return shape.layer(0);
        }
    }

    public record Metal(ResourceLocation id, Match match, int voxels, String material, int work, int melt,
                        boolean hardens, int cold, int tier, int colour) {
    }

    public record Tool(ResourceLocation id, Match match, String role, int tier, int uses) {
    }

    public record Fuel(ResourceLocation id, Match match, int heat) {
    }

    public record Quench(ResourceLocation id, Match match, String medium) {
    }

    private static volatile Map<ResourceLocation, Surface> surfaces = Map.of();
    private static volatile List<Stock> stock = List.of();
    private static volatile List<Pattern> patterns = List.of();
    private static volatile List<Metal> metals = List.of();
    private static volatile List<Tool> tools = List.of();
    private static volatile List<Fuel> fuels = List.of();
    private static volatile List<Quench> quench = List.of();

    /** The forging process id, for patterns worked on an anvil. */
    public static final ResourceLocation FORGING = ExilePrimal.id("forging");
    public static final String HAMMER = "hammer";
    public static final String CHISEL = "chisel";
    public static final String KNIFE = "knife";
    public static final String TONGS = "tongs";

    // ---- lookups ---------------------------------------------------------------------------------------------

    @Nullable
    public static Surface surface(ResourceLocation id) {
        return id == null ? null : surfaces.get(id);
    }

    public static List<Surface> surfaces() {
        return List.copyOf(surfaces.values());
    }

    /** The stock row a held item (lay {@code item}) or a placed block (lay {@code block}) is, for any surface. */
    public static Optional<Stock> stockFor(ItemStack stack) {
        for (Stock s : stock) {
            Surface surface = surface(s.surface());
            if (surface != null && surface.lay() == Lay.ITEM && s.match().test(stack)) {
                return Optional.of(s);
            }
        }
        return Optional.empty();
    }

    /** The stock row for a placed block worked with a tool of this role. */
    public static Optional<Stock> stockFor(BlockState state, String role) {
        for (Stock s : stock) {
            Surface surface = surface(s.surface());
            if (surface != null && surface.lay() == Lay.BLOCK && role.equals(surface.tool()) && s.match().test(state)) {
                return Optional.of(s);
            }
        }
        return Optional.empty();
    }

    public static List<Stock> stock() {
        return stock;
    }

    /** The patterns of a surface this material can be worked into, in wheel order. */
    public static List<Pattern> patterns(ResourceLocation surface, String material) {
        List<Pattern> out = new ArrayList<>();
        for (Pattern p : patterns) {
            if (p.surface().equals(surface) && p.accepts(material)) {
                out.add(p);
            }
        }
        return out;
    }

    public static List<Pattern> patterns() {
        return patterns;
    }

    @Nullable
    public static Pattern pattern(ResourceLocation id) {
        for (Pattern p : patterns) {
            if (p.id().equals(id)) {
                return p;
            }
        }
        return null;
    }

    public static Optional<Metal> metalFor(ItemStack stack) {
        for (Metal m : metals) {
            if (m.match().test(stack)) {
                return Optional.of(m);
            }
        }
        return Optional.empty();
    }

    @Nullable
    public static Metal metal(ResourceLocation id) {
        for (Metal m : metals) {
            if (m.id().equals(id)) {
                return m;
            }
        }
        return null;
    }

    /** The metal a material id names (a finished part remembers its material, not its stock). */
    @Nullable
    public static Metal metalOfMaterial(String material) {
        for (Metal m : metals) {
            if (m.material().equals(material)) {
                return m;
            }
        }
        return null;
    }

    public static List<Metal> metals() {
        return metals;
    }

    /** The tool row for a held item in a role, if it is one. */
    public static Optional<Tool> tool(ItemStack stack, String role) {
        for (Tool t : tools) {
            if (t.role().equals(role) && t.match().test(stack)) {
                return Optional.of(t);
            }
        }
        return Optional.empty();
    }

    public static boolean is(ItemStack stack, String role) {
        return tool(stack, role).isPresent();
    }

    public static List<Tool> tools() {
        return tools;
    }

    /** The heat a hearth reaches burning this, or 0 when it is not a hearth fuel row (it still burns, at the default). */
    public static int fuelHeat(ItemStack stack) {
        for (Fuel f : fuels) {
            if (f.match().test(stack)) {
                return f.heat();
            }
        }
        return 0;
    }

    public static List<Fuel> fuels() {
        return fuels;
    }

    /** The quench medium of a block, or null. */
    @Nullable
    public static String quenchMedium(BlockState state) {
        for (Quench q : quench) {
            if (q.match().test(state)) {
                return q.medium();
            }
        }
        return null;
    }

    public static List<Quench> quench() {
        return quench;
    }

    /** {@code tconstruct:flint} matches {@code tconstruct:flint#basalt}: a filter names the material, not the variant. */
    static boolean sameMaterial(String filter, String material) {
        int hash = material.indexOf('#');
        String base = hash < 0 ? material : material.substring(0, hash);
        return filter.equals(material) || filter.equals(base);
    }

    // ---- loading ---------------------------------------------------------------------------------------------

    /** Loads one folder's files (the same code on the server and, from the sync, on the client). */
    public static void load(String folder, Map<ResourceLocation, JsonElement> files) {
        switch (folder) {
            case "surfaces" -> surfaces = Map.copyOf(rows(files, folder, PrimalTables::surface).stream()
                    .collect(java.util.stream.Collectors.toMap(Surface::id, s -> s, (a, b) -> b)));
            case "stock" -> stock = rows(files, folder, PrimalTables::stock);
            case "patterns" -> {
                List<Pattern> rows = new ArrayList<>(rows(files, folder, PrimalTables::pattern));
                rows.sort(Comparator.comparingInt(Pattern::order).thenComparing(p -> p.id().toString()));
                patterns = List.copyOf(rows);
            }
            case "metals" -> metals = rows(files, folder, PrimalTables::metal);
            case "tools" -> tools = rows(files, folder, PrimalTables::tool);
            case "fuels" -> fuels = rows(files, folder, PrimalTables::fuel);
            case "quench" -> quench = rows(files, folder, PrimalTables::quench);
            default -> ExilePrimal.LOGGER.warn("Unknown Primal table {}", folder);
        }
    }

    public static final List<String> FOLDERS = List.of("surfaces", "stock", "patterns", "metals", "tools", "fuels", "quench");

    private interface RowReader<T> {
        @Nullable
        T read(ResourceLocation id, JsonObject json);
    }

    private static <T> List<T> rows(Map<ResourceLocation, JsonElement> files, String folder, RowReader<T> reader) {
        List<T> out = new ArrayList<>();
        files.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(e -> {
            try {
                T row = reader.read(e.getKey(), e.getValue().getAsJsonObject());
                if (row != null) {
                    out.add(row);
                }
            } catch (RuntimeException ex) {
                ExilePrimal.LOGGER.error("Primal {}: skipping {}: {}", folder, e.getKey(), ex.getMessage());
            }
        });
        ExilePrimal.LOGGER.info("Primal {}: {} rows", folder, out.size());
        return List.copyOf(out);
    }

    private static Surface surface(ResourceLocation id, JsonObject o) {
        Kind kind = Kind.valueOf(GsonHelper.getAsString(o, "kind").toUpperCase(Locale.ROOT));
        String tool = o.has("tool") ? GsonHelper.getAsString(o, "tool") : null;
        int layers = Math.max(1, Math.min(Voxels.MAX_LAYERS, GsonHelper.getAsInt(o, "layers", kind == Kind.SCULPT ? 8 : 1)));
        Lay lay = Lay.valueOf(GsonHelper.getAsString(o, "lay", "item").toUpperCase(Locale.ROOT));
        if (lay == Lay.BLOCK && tool == null) {
            throw new IllegalArgumentException("a surface laid from a block needs a tool");
        }
        JsonObject s = o.has("sounds") ? GsonHelper.getAsJsonObject(o, "sounds") : new JsonObject();
        Sounds sounds = new Sounds(sound(s, "hit", "minecraft:block.stone.hit"), sound(s, "done", "minecraft:block.stone.break"),
                sound(s, "ruin", "minecraft:block.stone.break"));
        return new Surface(id, kind, tool, layers, lay, GsonHelper.getAsString(o, "skill", ""),
                GsonHelper.getAsDouble(o, "effort", 6.0), sounds, GsonHelper.getAsString(o, "particle", "block"));
    }

    private static ResourceLocation sound(JsonObject o, String key, String fallback) {
        return ResourceLocation.parse(GsonHelper.getAsString(o, key, fallback));
    }

    @Nullable
    private static Stock stock(ResourceLocation id, JsonObject o) {
        Match match = Match.read(o);
        if (match.empty()) {
            return null; // every item it names is from a mod that is not loaded
        }
        boolean workable = GsonHelper.getAsBoolean(o, "workable", true);
        String material = GsonHelper.getAsString(o, "material", "");
        if (workable && material.isEmpty()) {
            throw new IllegalArgumentException("workable stock needs a material");
        }
        Block display = o.has("display")
                ? BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(GsonHelper.getAsString(o, "display"))).orElse(Blocks.STONE)
                : Blocks.STONE;
        return new Stock(id, ResourceLocation.parse(GsonHelper.getAsString(o, "surface")), match, material, display,
                workable, Math.max(1, GsonHelper.getAsInt(o, "voxels", Sculpt.VOXELS_PER_ITEM)),
                Math.max(1, GsonHelper.getAsInt(o, "uses", 48)));
    }

    @Nullable
    private static Pattern pattern(ResourceLocation id, JsonObject o) {
        Result result = Result.read(o.get("result"));
        if (!result.present()) {
            return null;
        }
        Voxels shape;
        if (o.has("layers")) {
            List<List<String>> layers = new ArrayList<>();
            for (JsonElement layer : GsonHelper.getAsJsonArray(o, "layers")) {
                layers.add(strings(layer.getAsJsonArray()));
            }
            shape = Voxels.parse(layers);
        } else {
            shape = Voxels.parseFlat(strings(GsonHelper.getAsJsonArray(o, "pattern")));
        }
        if (shape.voxels() == 0) {
            throw new IllegalArgumentException("the pattern keeps nothing");
        }
        List<String> materials = o.has("materials") ? strings(GsonHelper.getAsJsonArray(o, "materials")) : List.of();
        Heat.Temper temper = Heat.Temper.valueOf(GsonHelper.getAsString(o, "temper", "none").toUpperCase(Locale.ROOT));
        return new Pattern(id, ResourceLocation.parse(GsonHelper.getAsString(o, "surface")), shape, result,
                GsonHelper.getAsInt(o, "order", 100), materials, GsonHelper.getAsInt(o, "tier", 1), temper);
    }

    @Nullable
    private static Metal metal(ResourceLocation id, JsonObject o) {
        Match match = Match.read(o);
        if (match.empty()) {
            return null;
        }
        int voxels = Math.max(1, Math.min(Grid.SIZE * Grid.SIZE, GsonHelper.getAsInt(o, "voxels", 16)));
        return new Metal(id, match, voxels, GsonHelper.getAsString(o, "material"), GsonHelper.getAsInt(o, "work", 500),
                GsonHelper.getAsInt(o, "melt", 1085), GsonHelper.getAsBoolean(o, "hardens", false),
                GsonHelper.getAsInt(o, "cold", 0), GsonHelper.getAsInt(o, "tier", 1),
                (int) Long.parseLong(GsonHelper.getAsString(o, "colour", "FFB87333").replace("#", ""), 16));
    }

    @Nullable
    private static Tool tool(ResourceLocation id, JsonObject o) {
        Match match = Match.read(o);
        if (match.empty()) {
            return null;
        }
        return new Tool(id, match, GsonHelper.getAsString(o, "role"), GsonHelper.getAsInt(o, "tier", 1),
                Math.max(1, GsonHelper.getAsInt(o, "uses", 48)));
    }

    @Nullable
    private static Fuel fuel(ResourceLocation id, JsonObject o) {
        Match match = Match.read(o);
        return match.empty() ? null : new Fuel(id, match, GsonHelper.getAsInt(o, "heat"));
    }

    @Nullable
    private static Quench quench(ResourceLocation id, JsonObject o) {
        Match match = Match.read(o);
        return match.empty() ? null : new Quench(id, match, GsonHelper.getAsString(o, "medium", "water"));
    }

    private static List<String> strings(JsonArray a) {
        List<String> out = new ArrayList<>(a.size());
        for (JsonElement e : a) {
            out.add(e.getAsString());
        }
        return out;
    }
}

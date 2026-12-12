package com.cybersicilian.exile_core.heat;

import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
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

/**
 * The one shared materials table for block heat (Ian 2026-12-12, #3227): each block id or {@code #tag} with an
 * ignition and a melting point in degrees C, and the heat a flame, a lava flow and a lit hearth give. Data:
 * {@code data/<ns>/exile/block_heat/*.json}; files merge in id order, a later file's keys tried first and its sources
 * winning. Fire, melting and anything else that asks "does this block catch or run at this heat" reads here; the rule
 * that acts on it stays with its system (Exile Legends' heat hook). {@link #generation} counts reloads, so a consumer
 * that keeps its own view of the rows knows when to rebuild it.
 */
public final class BlockHeat extends SimpleJsonResourceReloadListener {
    public static final BlockHeat INSTANCE = new BlockHeat();
    /** No ignition or melting point. */
    public static final double NEVER = Double.NaN;

    /** One row: {@code match} is a block id or {@code #tag}; NaN means never. */
    public record Point(String match, double igniteC, double meltC) {
        public boolean never() { return Double.isNaN(igniteC) && Double.isNaN(meltC); }
    }

    /** The heat each source gives, degrees C. */
    public record Sources(double fireC, double lavaC, double hearthC) {
        public static final Sources DEFAULT = new Sources(600, 1000, 260);
    }

    private static volatile List<Point> rows = List.of();
    private static volatile Sources sources = Sources.DEFAULT;
    private static volatile int generation;
    private static final Map<Block, Point> CACHE = new ConcurrentHashMap<>();
    private static final Point NONE = new Point("", NEVER, NEVER);

    private BlockHeat() { super(new Gson(), "exile/block_heat"); }

    public static List<Point> rows() { return rows; }

    public static Sources sources() { return sources; }

    /** Bumped on every reload and tag update. */
    public static int generation() { return generation; }

    /** Tags changed (a data pack reload): the per-block answers are stale. */
    public static void tagsChanged() {
        CACHE.clear();
        generation++;
    }

    /** The first row this block answers to, or null when heat does not touch it. */
    public static Point of(BlockState state) {
        Point p = CACHE.computeIfAbsent(state.getBlock(), b -> {
            for (Point row : rows) if (matches(state, row.match())) return row;
            return NONE;
        });
        return p == NONE ? null : p;
    }

    private static boolean matches(BlockState state, String match) {
        if (match.startsWith("#")) {
            ResourceLocation tag = ResourceLocation.tryParse(match.substring(1));
            return tag != null && state.is(TagKey.create(Registries.BLOCK, tag));
        }
        ResourceLocation id = ResourceLocation.tryParse(match);
        return id != null && BuiltInRegistries.BLOCK.getKey(state.getBlock()).equals(id);
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        List<Point> merged = new ArrayList<>();
        Sources src = Sources.DEFAULT;
        for (Map.Entry<ResourceLocation, JsonElement> file : new TreeMap<>(files).entrySet()) {
            try {
                JsonObject o = file.getValue().getAsJsonObject();
                if (o.has("sources")) {
                    JsonObject s = GsonHelper.getAsJsonObject(o, "sources");
                    src = new Sources(GsonHelper.getAsDouble(s, "fire", src.fireC()),
                            GsonHelper.getAsDouble(s, "lava", src.lavaC()),
                            GsonHelper.getAsDouble(s, "hearth", src.hearthC()));
                }
                if (!o.has("blocks")) continue;
                List<Point> mine = new ArrayList<>();
                for (Map.Entry<String, JsonElement> e : GsonHelper.getAsJsonObject(o, "blocks").entrySet()) {
                    mine.add(point(e.getKey(), e.getValue().getAsJsonObject()));
                }
                mine.addAll(merged); // a later file's keys come first
                merged = mine;
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.warn("Bad block heat table {}: {}", file.getKey(), ex.getMessage());
            }
        }
        rows = List.copyOf(merged);
        sources = src;
        tagsChanged();
    }

    private static Point point(String match, JsonObject v) {
        if (GsonHelper.getAsBoolean(v, "never", false)) return new Point(match, NEVER, NEVER);
        return new Point(match, GsonHelper.getAsDouble(v, "ignite_c", NEVER), GsonHelper.getAsDouble(v, "melt_c", NEVER));
    }
}

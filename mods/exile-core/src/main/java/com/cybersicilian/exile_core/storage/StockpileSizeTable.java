package com.cybersicilian.exile_core.storage;

import com.cybersicilian.exile.rules.Stockpiles;
import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;

/**
 * Stockpile sizes by Construction level, and the two stockpile constants, from {@code data/<ns>/exile/stockpiles/*.json}:
 * <pre>{ "per_cell": 8, "rope_blocks_per_cordage": 4,
 *   "sizes": [ { "construction": 0, "max_side": 8, "max_height": 2 } ] }</pre>
 * {@code max_side} is the most ground a stockpile may cover each way, inside its posts; {@code per_cell} how many of
 * one block a cell holds as a pile; {@code rope_blocks_per_cordage} how many blocks of rope one cordage strings.
 * Rows from every file are merged; with none, exile-rules {@link Stockpiles#DEFAULT_SIZES} applies.
 */
public final class StockpileSizeTable extends SimpleJsonResourceReloadListener {
    public static final StockpileSizeTable INSTANCE = new StockpileSizeTable();
    public static final int DEFAULT_PER_CELL = 8, DEFAULT_ROPE_BLOCKS = 4;

    private volatile List<Stockpiles.Size> sizes = Stockpiles.DEFAULT_SIZES;
    private volatile int perCell = DEFAULT_PER_CELL, ropeBlocksPerCordage = DEFAULT_ROPE_BLOCKS;

    private StockpileSizeTable() { super(new Gson(), "exile/stockpiles"); }

    public Stockpiles.Size sizeFor(int constructionLevel) { return Stockpiles.sizeFor(sizes, constructionLevel); }

    /** How many of one block a stockpile cell holds (as a pile). */
    public int perCell() { return perCell; }

    /** Cordage a rope of {@code length} blocks takes: one per {@code rope_blocks_per_cordage} blocks, rounded up. */
    public int cordageFor(double length) { return Math.max(1, (int) Math.ceil(length / ropeBlocksPerCordage - 1.0e-9)); }

    /** Every size step, by Construction level (for the recipe viewer). */
    public List<Stockpiles.Size> sizes() { return sizes; }

    /** Blocks of rope one cordage strings. */
    public int ropeBlocksPerCordage() { return ropeBlocksPerCordage; }

    /** Loads the files directly (a remote client's copy, from {@code viewer/ViewerTables}). */
    public void load(Map<ResourceLocation, JsonElement> files) { apply(files, null, null); }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        List<Stockpiles.Size> out = new ArrayList<>();
        int[] cell = {DEFAULT_PER_CELL}, rope = {DEFAULT_ROPE_BLOCKS};
        files.forEach((file, json) -> {
            try {
                JsonObject root = json.getAsJsonObject();
                if (root.has("per_cell")) cell[0] = Math.max(1, GsonHelper.getAsInt(root, "per_cell"));
                if (root.has("rope_blocks_per_cordage")) rope[0] = Math.max(1, GsonHelper.getAsInt(root, "rope_blocks_per_cordage"));
                if (!root.has("sizes")) return;
                for (JsonElement e : GsonHelper.getAsJsonArray(root, "sizes")) {
                    JsonObject o = e.getAsJsonObject();
                    out.add(new Stockpiles.Size(GsonHelper.getAsInt(o, "construction", 0),
                            GsonHelper.getAsInt(o, "max_side"), GsonHelper.getAsInt(o, "max_height")));
                }
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.error("Bad stockpile size file {}: {}", file, ex.getMessage());
            }
        });
        sizes = out.isEmpty() ? Stockpiles.DEFAULT_SIZES : List.copyOf(out);
        perCell = cell[0];
        ropeBlocksPerCordage = rope[0];
        ExileCore.LOGGER.info("Exile Core: {} stockpile size rows, {} per cell, {} blocks of rope per cordage",
                sizes.size(), perCell, ropeBlocksPerCordage);
    }
}

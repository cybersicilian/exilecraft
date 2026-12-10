package com.cybersicilian.exile_wilderness.world.worldmap;

import com.cybersicilian.exile_wilderness.geo.drainage.Channel;
import com.cybersicilian.exile_wilderness.geo.drainage.DrainageGrid;
import com.cybersicilian.exile_wilderness.geo.drainage.DrainagePlan;
import com.cybersicilian.exile_wilderness.world.drainage.Drainage;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.concurrent.ExecutorService;
import java.util.function.Consumer;

/**
 * The overworld's own water on the world map (#1627), from the drainage plan the level generates with
 * (world/drainage/Drainage): a code for each map sample, and the plan's own cells with the way each drains and what it
 * gathers, so a reader can ink the courses and run them from the sea inland along the plan's parent links. The codes
 * are {@link DrainagePlan.Water}'s ordinals: 0 dry, 1 sea, 2 lake, 3 stream, 4 buried stream (docs/worldmap.md).
 */
final class WorldMapWater {
    /** The neighbour each down code (1 to 8) points to, as {di, dj}: east first, turning toward the south (+z). */
    static final int[][] DOWN = {{1, 0}, {1, 1}, {0, 1}, {-1, 1}, {-1, 0}, {-1, -1}, {0, -1}, {1, -1}};

    /** The water code of each sample of the map's grid (0 off the map), and the plan it was read from. */
    record Result(byte[] water, Drainage.Planned planned) {
    }

    private WorldMapWater() {
    }

    /** Reads every sample of the map's grid against the plan, a row at a time on the pool. */
    static Result run(ExecutorService pool, Drainage.Planned planned, WorldMapSampler.Result grids, int seaLevel,
                      Consumer<String> progress) throws Exception {
        Channel channel = planned.channel();
        int size = grids.size();
        byte[] water = new byte[size * size];
        WorldMapJobs.rows(pool, size, j -> {
            int z = grids.origin() + j * grids.step();
            for (int i = 0; i < size; i++) {
                int k = j * size + i;
                if (grids.biome()[k] != (short) WorldMapSampler.VOID) {
                    int x = grids.origin() + i * grids.step();
                    water[k] = (byte) at(channel, x, z, grids.height()[k], seaLevel).ordinal();
                }
            }
        }, "water", progress);
        return new Result(water, planned);
    }

    /**
     * One column's water: a lake where its shore reaches the column (the shore Channel paints, not the cells' squares),
     * a stream or a buried one where the column's plan cell carries one, the sea where the ground lies under still
     * sea water, else dry.
     */
    static DrainagePlan.Water at(Channel channel, int x, int z, int height, int seaLevel) {
        if (channel.lakeAt(x, z) != DrainagePlan.DRY) {
            return DrainagePlan.Water.LAKE;
        }
        int cell = channel.cellAt(x, z);
        DrainagePlan.Water w = cell < 0 ? DrainagePlan.Water.DRY : channel.plan().water(cell);
        if (w == DrainagePlan.Water.STREAM || w == DrainagePlan.Water.BURIED) {
            return w;
        }
        return height < seaLevel - 1 ? DrainagePlan.Water.SEA : DrainagePlan.Water.DRY;
    }

    /**
     * The plan at its own cells: {@code {cell, origin, size, streamArea, riverArea, kind: u8, down: u8, catchment: f32}}.
     * {@code kind} is each cell's water code, {@code down} the neighbour it drains to (an index into {@link #DOWN} plus
     * one, 0 where it reaches the sea), {@code catchment} the rain gathered there in cells of full rain.
     */
    static JsonObject plan(Drainage.Planned planned) throws IOException {
        DrainagePlan plan = planned.plan();
        DrainageGrid g = plan.grid();
        int n = g.cells();
        byte[] kind = new byte[n];
        byte[] down = new byte[n];
        ByteBuffer catchment = ByteBuffer.allocate(n * 4).order(ByteOrder.LITTLE_ENDIAN);
        for (int c = 0; c < n; c++) {
            kind[c] = (byte) plan.water(c).ordinal();
            down[c] = (byte) down(g, c, plan.parent(c));
            catchment.putFloat(c * 4, plan.catchment(c));
        }
        JsonObject o = new JsonObject();
        o.addProperty("cell", g.cell());
        o.addProperty("origin", g.origin());
        o.addProperty("size", g.size());
        o.addProperty("streamArea", plan.config().streamArea());
        o.addProperty("riverArea", planned.config().riverArea());
        o.addProperty("kind", WorldMapPage.gzip(kind));
        o.addProperty("down", WorldMapPage.gzip(down));
        o.addProperty("catchment", WorldMapPage.gzip(catchment.array()));
        return o;
    }

    /** The down code from a cell to its parent: 0 for the sea (or a parent that isn't a neighbour), else 1 to 8. */
    static int down(DrainageGrid g, int cell, int parent) {
        if (parent < 0) {
            return 0;
        }
        int di = g.col(parent) - g.col(cell);
        int dj = g.row(parent) - g.row(cell);
        for (int d = 0; d < DOWN.length; d++) {
            if (DOWN[d][0] == di && DOWN[d][1] == dj) {
                return d + 1;
            }
        }
        return 0;
    }
}

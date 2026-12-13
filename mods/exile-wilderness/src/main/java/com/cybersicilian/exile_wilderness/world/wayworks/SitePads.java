package com.cybersicilian.exile_wilderness.world.wayworks;

import com.cybersicilian.exile_core.world.gen.QuickSite;
import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.world.sky.Lift;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.DoubleBinaryOperator;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import org.jetbrains.annotations.Nullable;

/**
 * Wayworks' graded sites (#3488): the starts of chosen structure sets, found from the seed alone, each given a level pad
 * in the terrain before any chunk is built, the way Flight grades its parcels so the land meets the streets. A settlement
 * on a pad needs no search for dry, level ground; that search, and the town layouts it threw away, were a quarter of a
 * new world's generation time (2026-12-12 profile).
 *
 * <p>A pad holds the terrain's offset (two-dimensional, in {@link Lift} units) at its start's chunk middle out to
 * {@code flat} blocks, easing back to the land over {@code blend} more. Its level is the land's own height at the middle,
 * so nothing is raised from the sea: where that is under {@link #LOWEST} or over {@link #HIGHEST} there is no pad, and
 * the start keeps its own search. Only random-spread placements are graded, whose starts (frequency, globe keep and
 * exclusion zones included) the seed decides without reading terrain.
 */
public final class SitePads {
    static final int LOWEST = 65, HIGHEST = 200;
    /** Pads are found per cell of this many blocks a side, and kept per cell. */
    private static final int CELL_BITS = 6;
    private static final int MAX_CELLS = 1 << 16;
    private static final String DATA = "/data/exile_wilderness/wayworks/graded_sites.json";

    /** One graded set: its placement, its structures' quick word, its pad's flat radius and blend, in blocks. */
    private record Graded(RandomSpreadStructurePlacement placement, List<QuickSite> quick, int flat, int blend, String town) {
        int reach() {
            return flat + blend;
        }
    }

    /** A start's pad. Its level is read from the land the first time a column near it asks. */
    static final class Pad {
        final int x, z, flat, blend;
        /** The Wayworks town size laid on it ({@code graded_sites.json}'s town), or null. */
        @Nullable
        final String town;
        private volatile double offset = Double.NaN;

        Pad(int x, int z, int flat, int blend, @Nullable String town) {
            this.x = x;
            this.z = z;
            this.flat = flat;
            this.blend = blend;
            this.town = town;
        }

        /** False only once its level is known to be off the land (under the shore, over the peaks). */
        boolean mayLevel() {
            double o = offset;
            return Double.isNaN(o) || levelled(o);
        }

        double offset(DoubleBinaryOperator land) {
            double o = offset;
            if (Double.isNaN(o)) offset = o = land.applyAsDouble(x, z);
            return o;
        }

        boolean levelled(double o) {
            double h = Lift.height(o);
            return h >= LOWEST && h <= HIGHEST;
        }
    }

    private static final Pad[] NONE = new Pad[0];

    private final List<Graded> sets;
    private final ChunkGeneratorStructureState state;
    private final ConcurrentHashMap<Long, Pad[]> cells = new ConcurrentHashMap<>();
    /** Every pad by its start chunk, so the start and every cell share one level. */
    private final ConcurrentHashMap<Long, Pad> pads = new ConcurrentHashMap<>();

    private SitePads(List<Graded> sets, ChunkGeneratorStructureState state) {
        this.sets = sets;
        this.state = state;
    }

    /** The overworld's graded sets, or null when none of the listed sets is present or random-spread. */
    @Nullable
    static SitePads of(ServerLevel level) {
        var registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE_SET);
        List<Graded> sets = new ArrayList<>();
        for (JsonElement e : read().getAsJsonArray("sets")) {
            JsonObject o = e.getAsJsonObject();
            var id = ResourceLocation.parse(o.get("set").getAsString());
            StructureSet set = registry.get(ResourceKey.create(Registries.STRUCTURE_SET, id));
            if (set == null) continue;
            if (!(set.placement() instanceof RandomSpreadStructurePlacement spread)) {
                ExileWilderness.LOGGER.warn("Wayworks grades random-spread sets only; {} is left as it lands", id);
                continue;
            }
            List<QuickSite> quick = new ArrayList<>();
            for (StructureSet.StructureSelectionEntry entry : set.structures()) {
                if (entry.structure().value() instanceof QuickSite q) quick.add(q);
            }
            sets.add(new Graded(spread, quick, o.get("flat").getAsInt(), o.get("blend").getAsInt(),
                    o.has("town") ? o.get("town").getAsString() : null));
        }
        if (sets.isEmpty()) return null;
        ExileWilderness.LOGGER.info("Wayworks levels the ground for {} structure sets before they generate", sets.size());
        return new SitePads(sets, level.getChunkSource().getGeneratorState());
    }

    private static JsonObject read() {
        try (var in = SitePads.class.getResourceAsStream(DATA)) {
            if (in == null) throw new IllegalStateException("Missing " + DATA);
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (java.io.IOException ex) {
            throw new IllegalStateException(ex);
        }
    }

    /**
     * The offset at block x, z with any pad over it: the land's offset eased toward the nearest pad's level.
     * {@code land} gives the ungraded offset at a column (Wayworks relief over the pack's own).
     */
    double grade(int x, int z, double offset, DoubleBinaryOperator land) {
        double best = 0, level = offset;
        for (Pad p : near(x, z)) {
            double d = Math.hypot(x - p.x, z - p.z);
            if (d >= p.flat + p.blend) continue;
            double o = p.offset(land);
            if (!p.levelled(o)) continue;
            double w = d <= p.flat ? 1 : ease(1 - (d - p.flat) / p.blend);
            if (w > best) {
                best = w;
                level = o;
            }
        }
        return best == 0 ? offset : offset + best * (level - offset);
    }

    /**
     * Whether a start at block x, z stands on a levelled pad. Its level is known once any column near it was computed:
     * a caller should read the ground there first ({@code getBaseHeight}), which computes it.
     */
    boolean graded(int x, int z) {
        Pad p = pads.get(ChunkPos.asLong(x >> 4, z >> 4));
        if (p == null || p.x != x || p.z != z) return false;
        double o = p.offset;
        return !Double.isNaN(o) && p.levelled(o);
    }

    /** The pads within {@code radius} blocks of x, z that carry a Wayworks town, each once. */
    List<Pad> towns(int x, int z, int radius) {
        java.util.Set<Pad> out = new java.util.LinkedHashSet<>();
        for (int cx = (x - radius) >> CELL_BITS; cx <= (x + radius) >> CELL_BITS; cx++) {
            for (int cz = (z - radius) >> CELL_BITS; cz <= (z + radius) >> CELL_BITS; cz++) {
                for (Pad p : near(cx << CELL_BITS, cz << CELL_BITS)) {
                    if (p.town != null && p.mayLevel() && Math.hypot(p.x - x, p.z - z) <= radius) out.add(p);
                }
            }
        }
        return new ArrayList<>(out);
    }

    private static double ease(double t) {
        t = Math.clamp(t, 0.0, 1.0);
        return t * t * (3 - 2 * t);
    }

    private Pad[] near(int x, int z) {
        long key = ChunkPos.asLong(x >> CELL_BITS, z >> CELL_BITS);
        Pad[] found = cells.get(key);
        if (found != null) return found;
        if (cells.size() > MAX_CELLS) cells.clear();
        found = find(x >> CELL_BITS, z >> CELL_BITS);
        cells.put(key, found);
        return found;
    }

    /** The pads that reach into cell cx, cz: each set's spread cells around it, their starts kept as generation keeps them. */
    private Pad[] find(int cx, int cz) {
        int bx0 = cx << CELL_BITS, bz0 = cz << CELL_BITS, bx1 = bx0 + (1 << CELL_BITS), bz1 = bz0 + (1 << CELL_BITS);
        long seed = state.getLevelSeed();
        List<Pad> out = new ArrayList<>();
        for (Graded g : sets) {
            int spacing = g.placement().spacing(), r = g.reach();
            for (int i = Math.floorDiv((bx0 - r) >> 4, spacing); i <= Math.floorDiv((bx1 + r) >> 4, spacing); i++) {
                for (int j = Math.floorDiv((bz0 - r) >> 4, spacing); j <= Math.floorDiv((bz1 + r) >> 4, spacing); j++) {
                    ChunkPos c = g.placement().getPotentialStructureChunk(seed, i * spacing, j * spacing);
                    int px = c.getMiddleBlockX(), pz = c.getMiddleBlockZ();
                    if (px + r < bx0 || px - r >= bx1 || pz + r < bz0 || pz - r >= bz1) continue;
                    if (!stands(g, px, pz) || !g.placement().isStructureChunk(state, c.x, c.z)) continue;
                    out.add(pads.computeIfAbsent(c.toLong(), k -> new Pad(px, pz, g.flat(), g.blend(), g.town())));
                }
            }
        }
        return out.isEmpty() ? NONE : out.toArray(Pad[]::new);
    }

    private static boolean stands(Graded g, int x, int z) {
        if (g.quick().isEmpty()) return true;
        for (QuickSite q : g.quick()) if (q.mayStand(x, z)) return true;
        return false;
    }
}

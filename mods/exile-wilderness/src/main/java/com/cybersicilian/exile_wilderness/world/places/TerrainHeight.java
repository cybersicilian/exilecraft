package com.cybersicilian.exile_wilderness.world.places;

import com.cybersicilian.exile_wilderness.world.drainage.LandSurface;
import com.cybersicilian.exile_wilderness.world.wayworks.WayworksGenerator;
import com.google.common.collect.MapMaker;
import java.util.concurrent.ConcurrentMap;
import javax.annotation.Nullable;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;

/**
 * The land's height at a column, where solid ground starts: what {@code getBaseHeight(OCEAN_FLOOR_WG)} answers, for
 * about half the work. It reads the same interpolated noise column, but with the aquifer and ore veins left out. A
 * height probe only asks where solid ground starts, and an aquifer only decides what fills the empty blocks (water,
 * lava or air), yet it costs about half of every probe (profiled on the world map, 2026-12-01). The one solid an aquifer
 * adds, the thin barrier between two aquifers, is ignored. A generator that isn't noise-based gets its own answer.
 * Pure in the seed, from any thread.
 *
 * <p>Answers are kept by column ({@link #at}; 16 MiB at most), and each thread keeps its last few noise cells open, so
 * a column next to one already read costs only the interpolation, not a new fill of the noise (NoiseColumn#moveTo).
 * The region survey reads mostly such neighbours (climbs, river and border scans), and the same columns many times.
 */
public final class TerrainHeight {
    /** Tiles of answers held at most: 4096 × 4 KiB. */
    private static final int TILES = 4096;
    /** Noise cells each thread keeps open. */
    private static final int OPEN = 4;

    private final ChunkGenerator generator;
    private final RandomState random;
    private final LevelHeightAccessor heights;
    @Nullable
    private final NoiseGeneratorSettings bare;
    private final Aquifer.FluidPicker fluids;
    /**
     * A new world's quicker reading of the top (WayworksGenerator#quickTerrain, #3452), or null for the full fill. Read
     * only through {@link #probe}: each thread gets its own copy with column caches (LandSurface#forThread), which
     * works each column's 2-D noise out once rather than at every height tried, and reads flat-cached functions at
     * y = 0 as chunk fill does (the shared reading takes them at whatever height it tries, which strays on ridged
     * mountains).
     */
    @Nullable
    private final LandSurface quick;
    /** Each thread's copy of {@link #quick}, dropped with its thread or with this reading (as Drainage keeps its probes). */
    private final ConcurrentMap<Thread, LandSurface> probes = new MapMaker().weakKeys().makeMap();
    private final ColumnCache tops = new ColumnCache(TILES, this::top);
    /** This thread's open noise cells, the latest first. */
    private final ThreadLocal<NoiseColumn[]> open = ThreadLocal.withInitial(() -> new NoiseColumn[OPEN]);

    public TerrainHeight(ChunkGenerator generator, RandomState random, LevelHeightAccessor heights) {
        this.generator = generator;
        this.random = random;
        this.heights = heights;
        this.quick = WayworksGenerator.quickTerrain(generator) ? LandSurface.of(generator, random, heights) : null;
        NoiseGeneratorSettings s = NoiseColumn.settings(generator);
        if (s != null) {
            this.bare = new NoiseGeneratorSettings(s.noiseSettings(), s.defaultBlock(), s.defaultFluid(), s.noiseRouter(),
                    s.surfaceRule(), s.spawnTarget(), s.seaLevel(), s.disableMobGeneration(), false, false,
                    s.useLegacyRandomSource());
            Aquifer.FluidStatus sea = new Aquifer.FluidStatus(s.seaLevel(), s.defaultFluid());
            this.fluids = (x, y, z) -> sea; // only fills empty blocks, which a height probe never stops on
        } else {
            this.bare = null;
            this.fluids = (x, y, z) -> null;
        }
    }

    /** Answer of {@link #floor} for a column solid from roof to bottom. */
    public static final int SOLID = Integer.MIN_VALUE;

    /** The y just above the top solid block of the column at (x, z), or the world's floor if none. */
    public int at(int x, int z) {
        if (bare == null) {
            return generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, heights, random);
        }
        return tops.at(x, z);
    }

    /**
     * Under a ceiling (the Nether, the Undergarden): going down through the roof to the first open block, then on to
     * the first solid one, the floor of the highest open space; the y just above it. {@link #SOLID} for a column solid
     * all the way down, the world's floor when the open space reaches it.
     */
    public int floor(int x, int z) {
        if (bare == null) {
            return generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, heights, random);
        }
        return scan(x, z, true);
    }

    /** The y above the top solid block: by surface search on a world that asks for it, else by the full column. */
    private int top(int x, int z) {
        return quick != null ? probe().surface(x, z) + 1 : scan(x, z, false);
    }

    /** This thread's copy of {@link #quick}, with its own column caches. */
    private LandSurface probe() {
        return probes.computeIfAbsent(Thread.currentThread(), t -> quick.forThread());
    }

    private int scan(int x, int z, boolean belowRoof) {
        boolean open = !belowRoof;
        NoiseColumn column = column(x, z);
        for (int y = column.maxY(); y >= column.minY(); y--) {
            boolean solid = Heightmap.Types.OCEAN_FLOOR_WG.isOpaque().test(column.at(y));
            if (solid && open) {
                return y + 1;
            }
            open |= !solid;
        }
        return open ? heights.getMinBuildHeight() : SOLID;
    }

    /** The column at (x, z) from one of this thread's open noise cells, opening its cell (and closing the oldest) if none holds it. */
    private NoiseColumn column(int x, int z) {
        NoiseColumn[] cells = open.get();
        int found = cells.length - 1;
        for (int i = 0; i < cells.length; i++) {
            if (cells[i] != null && cells[i].holds(x, z)) {
                found = i;
                break;
            }
        }
        NoiseColumn c = cells[found];
        if (c == null || !c.holds(x, z)) {
            if (c != null) {
                c.close();
            }
            c = new NoiseColumn(random, bare, fluids, heights, x, z);
        } else {
            c.moveTo(x, z);
        }
        System.arraycopy(cells, 0, cells, 1, found);
        cells[0] = c;
        return c;
    }
}

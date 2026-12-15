package com.cybersicilian.exile_wilderness.world.capital;

import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.api.RealmSites;
import com.cybersicilian.exile_wilderness.city.CityStyle;
import com.cybersicilian.exile_wilderness.world.landmark.HistorySeats;
import com.cybersicilian.exile_wilderness.world.landmark.LandmarkNames;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import com.cybersicilian.exile_wilderness.world.wayworks.SiteSurveys;
import com.cybersicilian.exile_wilderness.world.landmark.SiteSearch;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/**
 * A faction capital: one walled city per style ({@code "capital": "settler"}), placed like a landmark by ring
 * (exile_wilderness:landmark placement). The start looks for dry, fairly level ground round its chunk: a few candidate
 * centres, each sampled across the city's whole footprint, the flattest dry one wins and the city is levelled to its
 * median ground. The city is cut into one piece per chunk ({@link CapitalPiece}), each replanning the same city from
 * the style and seed and laying its own share.
 *
 * <p>A capital is a guaranteed landmark, so rough or wet ground never cancels it (#3449: on the Wayworks Normal world,
 * a third sea and Tectonic relief, every candidate could fail and no capital stood). When no candidate is dry and level
 * the least wet, then flattest, wins, and the city stands on its own fill behind its retaining wall (CityGround).
 * Candidates reach as far from the chunk as the city's size allows while every piece stays in the chunks vanilla
 * references round a start (eight each way).
 *
 * <p>In a world with a history, the structure set's {@code "seat"} stands the city on its people's seat (HistorySeats,
 * #1685), and a city on a seat bears the seat's name in its title ("Ashford, Seat of the Crown" with the ledger's name
 * for Ashford), so the Chronicle and the city agree.
 */
public final class CapitalStructure extends Structure {
    public static final MapCodec<CapitalStructure> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            settingsCodec(i),
            Codec.STRING.fieldOf("capital").forGetter(s -> s.capital),
            Codec.INT.optionalFieldOf("min_radius", 0).forGetter(s -> s.minRadius),
            Codec.INT.optionalFieldOf("max_radius", Integer.MAX_VALUE).forGetter(s -> s.maxRadius)
    ).apply(i, CapitalStructure::new));

    /** Blocks past the wall's foot over which the levelled city eases back into the land. */
    static final int SKIRT = 8;
    /** Height of each piece above and below the city's ground, room for the spire and the fill. */
    static final int BELOW = 24;
    static final int ABOVE = 64;
    /** Ground sample spacing, and how much of the footprint may be water or how far its ground may spread. */
    private static final int STEP = 14;
    private static final double MAX_WET = 0.06;
    private static final int MAX_SPREAD = 16;
    /** Candidate centres round the chunk, as fractions of the room the city leaves ({@link #slack}): the middle, then a
     * ring of eight at full reach and four at half. */
    private static final double[][] OFFSETS = {{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}, {0.7, 0.7}, {-0.7, 0.7},
            {0.7, -0.7}, {-0.7, -0.7}, {0.5, 0}, {-0.5, 0}, {0, 0.5}, {0, -0.5}};
    /** Chunks vanilla references round a start each way (ChunkGenerator.createReferences); pieces past them never lay. */
    private static final int REFERENCED = 8;
    /** The farthest a candidate centre moves from the chunk's middle, however small the city. */
    private static final int MAX_SHIFT = 48;

    final String capital;
    final int minRadius;
    final int maxRadius;

    public CapitalStructure(StructureSettings settings, String capital, int minRadius, int maxRadius) {
        super(settings);
        this.capital = capital;
        this.minRadius = minRadius;
        this.maxRadius = maxRadius;
    }

    @Override
    public Optional<GenerationStub> findGenerationPoint(GenerationContext ctx) {
        CityStyle style = Capitals.style(capital);
        if (style == null) {
            return Optional.empty();
        }
        ChunkPos chunk = ctx.chunkPos();
        double r = Math.hypot(chunk.getMiddleBlockX(), chunk.getMiddleBlockZ());
        if (r < minRadius || r > maxRadius) {
            return Optional.empty();
        }
        int reach = style.radius() + SKIRT;
        SiteSearch.Site best = SiteSurveys.capital(ctx, reach, () -> choose(ctx, reach));
        if (best==null) return Optional.empty();
        int baseY = Math.max(best.surface()+1,ctx.chunkGenerator().getSeaLevel()+2);
        BlockPos origin = new BlockPos(best.x(),baseY,best.z());
        long seed = ctx.seed() ^ origin.asLong() * 0x9E3779B97F4A7C15L ^ capital.hashCode();
        RandomSource rnd = RandomSource.create(seed);
        LandmarkNames.Culture culture = LandmarkNames.culture(style.culture(), LandmarkNames.Culture.SETTLER);
        String title = style.titles().get(rnd.nextInt(style.titles().size()));
        // On its people's seat in the history (#1685) the city bears the seat's name, as the Chronicle spells it.
        Optional<RealmSites.Placed> seat = HistorySeats.near(ExileServices.realmSites(), capital,
                chunk.getMiddleBlockX(), chunk.getMiddleBlockZ());
        String first = seat.map(RealmSites.Placed::name).orElseGet(() -> LandmarkNames.name(culture, rnd));
        // What the history did at the seat leaves its set pieces in the city (#3121); nothing without a history.
        com.cybersicilian.exile_wilderness.city.CityHistory history = seat
                .map(p -> CityScars.history(ExileServices.realmSites(), p))
                .orElse(com.cybersicilian.exile_wilderness.city.CityHistory.NONE);
        String name = LandmarkNames.claim("capital:" + capital, String.format(title, first), culture, style.titles(), seed);
        return Optional.of(new GenerationStub(origin, builder -> {
            for (BoundingBox tile : tiles(origin, reach, ABOVE + style.layout().rise())) {
                builder.addPiece(new CapitalPiece(capital, seed, origin, name, tile, history));
            }
            // After the tiles, so in each chunk the ground is laid before a designed building stands on it (#3415).
            CapitalTemplates.pieces(ctx.structureTemplateManager(), Capitals.plan(capital, seed), origin)
                    .forEach(builder::addPiece);
        }));
    }

    /** One box per chunk column the city and its skirt touch, reaching {@code above} over the city's base (#2264). */
    static List<BoundingBox> tiles(BlockPos origin, int reach, int above) {
        List<BoundingBox> out = new ArrayList<>();
        int cx0 = (origin.getX() - reach) >> 4;
        int cx1 = (origin.getX() + reach) >> 4;
        int cz0 = (origin.getZ() - reach) >> 4;
        int cz1 = (origin.getZ() + reach) >> 4;
        for (int cx = cx0; cx <= cx1; cx++) {
            for (int cz = cz0; cz <= cz1; cz++) {
                int x0 = cx << 4;
                int z0 = cz << 4;
                int nx = Math.clamp(origin.getX(), x0, x0 + 15) - origin.getX();
                int nz = Math.clamp(origin.getZ(), z0, z0 + 15) - origin.getZ();
                if (Math.max(Math.abs(nx), Math.abs(nz)) <= reach) {
                    out.add(new BoundingBox(x0, origin.getY() - BELOW, z0, x0 + 15, origin.getY() + above, z0 + 15));
                }
            }
        }
        return out;
    }

    /**
     * The city's ground (cached per chunk by SiteSurveys): the flattest fit candidate, else the least wet, then flattest,
     * so a guaranteed capital always stands (#3449). Never null.
     */
    private SiteSearch.Site choose(GenerationContext ctx, int reach) {
        ChunkPos chunk = ctx.chunkPos();
        int shift = slack(reach);
        Site best = null;
        for (int i = 0; i < OFFSETS.length && (shift > 0 || i == 0); i++) {
            // Good ground among the middle and the four full shifts is enough; the rest are tried only for bad ground.
            if (i == 5 && best.fit()) {
                break;
            }
            Site s = survey(ctx, chunk.getMiddleBlockX() + (int) Math.round(OFFSETS[i][0] * shift),
                    chunk.getMiddleBlockZ() + (int) Math.round(OFFSETS[i][1] * shift), reach);
            if (best == null || s.better(best)) {
                best = s;
            }
        }
        if (!best.fit()) {
            com.cybersicilian.exile_wilderness.ExileWilderness.LOGGER.info(
                    "Capital {} at ({}, {}): no dry, level ground in reach ({} of {} samples wet, ground spread {}); built on fill",
                    capital, best.x, best.z, best.wet, best.samples, best.spread);
        }
        return new SiteSearch.Site(best.x, best.median, best.z);
    }

    /**
     * How far a candidate centre may move from its chunk's middle with every piece of a city of this reach still in the
     * referenced chunks: the start chunk's middle is 8 blocks in, so the far edge allows 16 x 8 + 7 - reach and the near
     * edge 16 x 8 + 8 - reach; never negative, never past {@link #MAX_SHIFT}.
     */
    static int slack(int reach) {
        return Math.clamp(16 * REFERENCED + 7 - reach, 0, MAX_SHIFT);
    }

    /** A candidate centre's ground: its median floor, how uneven (p90 - p10) and how many of its samples are water. */
    record Site(int x, int z, int median, int spread, int wet, int samples) {
        /** Dry and level enough to build on as it lies. */
        boolean fit() {
            return wet <= Math.ceil(samples * MAX_WET) && spread <= MAX_SPREAD;
        }

        /** Fit beats unfit; between fit sites the flatter, between unfit the drier, then the flatter. */
        boolean better(Site o) {
            if (fit() != o.fit()) {
                return fit();
            }
            if (!fit() && wet != o.wet) {
                return wet < o.wet;
            }
            return spread < o.spread;
        }
    }

    /** The ground under a candidate centre's footprint, sampled every {@link #STEP} blocks. */
    private static Site survey(GenerationContext ctx, int x, int z, int reach) {
        ChunkGenerator gen = ctx.chunkGenerator();
        LevelHeightAccessor height = ctx.heightAccessor();
        RandomState noise = ctx.randomState();
        int n = (2 * reach / STEP + 1) * (2 * reach / STEP + 1);
        int[] floors = new int[n];
        int count = 0;
        int wet = 0;
        for (int dx = -reach; dx <= reach; dx += STEP) {
            for (int dz = -reach; dz <= reach; dz += STEP) {
                int floor = gen.getFirstOccupiedHeight(x + dx, z + dz, Heightmap.Types.OCEAN_FLOOR_WG, height, noise);
                int surface = gen.getFirstOccupiedHeight(x + dx, z + dz, Heightmap.Types.WORLD_SURFACE_WG, height, noise);
                if (surface > floor) {
                    wet++;
                }
                floors[count++] = floor;
            }
        }
        Arrays.sort(floors, 0, count);
        return new Site(x, z, floors[count / 2], floors[count * 9 / 10] - floors[count / 10], wet, count);
    }

    @Override
    public StructureType<?> type() {
        return Capitals.STRUCTURE.get();
    }
}

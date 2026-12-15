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
 * centres, each sampled across the city's whole footprint, the flattest dry one wins (the least wet and uneven one when
 * none is dry and level, #3449: the capital's one spot is never refused) and the city is levelled to its median
 * ground. The city is cut into one piece per chunk ({@link CapitalPiece}), each replanning the same city from the style
 * and seed and laying its own share.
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
    /** Candidate centres round the chunk; small, so every piece stays inside the eight chunks a start may reach. */
    private static final int[][] OFFSETS = {{0, 0}, {20, 0}, {-20, 0}, {0, 20}, {0, -20}};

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
        SiteSearch.Site best = SiteSurveys.capital(ctx,reach,() -> choose(ctx,reach));
        int baseY = Math.max(best.surface()+1,ctx.chunkGenerator().getSeaLevel()+2);
        BlockPos origin = new BlockPos(best.x(),baseY,best.z());
        long seed = ctx.seed() ^ origin.asLong() * 0x9E3779B97F4A7C15L ^ capital.hashCode();
        RandomSource rnd = RandomSource.create(seed);
        LandmarkNames.Culture culture = LandmarkNames.culture(style.culture());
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
     * The flattest dry candidate; when none is dry and level enough, the least bad one (#3449). A capital has one
     * guaranteed spot inside the border, so refusing it would leave the world without that city; the city levels to
     * the median ground and eases back over its skirt, which a rough site only makes steeper.
     */
    private static SiteSearch.Site choose(GenerationContext ctx, int reach) {
        Site best = null;
        Site fallback = null;
        var chunk=ctx.chunkPos();
        for (int[] o : OFFSETS) {
            Site s = survey(ctx,chunk.getMiddleBlockX()+o[0],chunk.getMiddleBlockZ()+o[1],reach);
            if (s.fits() && (best==null || s.spread<best.spread)) best = s;
            if (fallback==null || s.badness()<fallback.badness()) fallback = s;
            if (best!=null && best.spread==0) break;
        }
        Site site = best!=null ? best : fallback;
        return new SiteSearch.Site(site.x,site.median,site.z);
    }

    private record Site(int x, int z, int median, int spread, int wet, int samples) {
        boolean fits() {
            return wet <= Math.ceil(samples * MAX_WET) && spread <= MAX_SPREAD;
        }

        /** Spread in blocks, with every 1% of wet footprint counted as a block of spread. */
        double badness() {
            return spread + 100.0 * wet / samples;
        }
    }

    /** The ground under a candidate centre's footprint: its median floor, p10-p90 spread and wet share. */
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
        Arrays.sort(floors,0,count);
        int spread = floors[count * 9 / 10] - floors[count / 10];
        return new Site(x, z, floors[count / 2], spread, wet, count);
    }

    @Override
    public StructureType<?> type() {
        return Capitals.STRUCTURE.get();
    }
}

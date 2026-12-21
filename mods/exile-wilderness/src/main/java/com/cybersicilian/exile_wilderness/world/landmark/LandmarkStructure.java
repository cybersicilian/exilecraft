package com.cybersicilian.exile_wilderness.world.landmark;

import com.cybersicilian.exile_wilderness.geo.Geography;
import com.cybersicilian.exile_wilderness.world.places.Places;
import com.cybersicilian.exile_wilderness.world.sea.SeaDeeps;
import com.cybersicilian.exile_wilderness.world.wayworks.SiteSurveys;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/**
 * One landmark: a named, hand-shaped ruin built in code by its kind's builder. The start looks around its chunk for
 * the highest dry ground (a ruin on a hill reads from far off), and gives up rather than build in water, unless
 * its kind stands in shallow water (the hedge hut on its stilts). A kind with a slope limit (the wayside: camps,
 * folds, yards) skips spots whose footprint rises or falls more than that. min_radius and max_radius keep a
 * structure placed by vanilla's spread inside a band of distance from the Foundry, which is how the wayside
 * follows the rings. The search itself is {@link SiteSearch}: it reads a height only where it can change the pick.
 * A landmark with a "summit" ({@link SummitSite}) stands instead on the top of the mountain its chunk owns, and takes
 * the peak's name from the geography under it (the overworld's, for the Welkin). A landmark with a "floor_y" is
 * underground (the Hushed City): its origin stands at that height under the chunk's middle, its biome is read there,
 * and its builder carves its own cavern, so neither water nor slope matters. A landmark with a "floor_scan" stands under
 * a roof (the Nether): the chunk's middle column is read down from that height to the first solid, dry floor with
 * open air over it as high as the kind reaches up (or 8), above the lava sea; none, and it gives up.
 */
public final class LandmarkStructure extends Structure {
    public static final MapCodec<LandmarkStructure> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            settingsCodec(i),
            Codec.STRING.fieldOf("landmark").forGetter(s -> s.kind),
            Codec.INT.optionalFieldOf("min_radius", 0).forGetter(s -> s.minRadius),
            Codec.INT.optionalFieldOf("max_radius", Integer.MAX_VALUE).forGetter(s -> s.maxRadius),
            SummitSite.CODEC.optionalFieldOf("summit").forGetter(s -> s.summit),
            Codec.INT.optionalFieldOf("floor_y").forGetter(s -> s.floorY),
            Codec.INT.optionalFieldOf("floor_scan").forGetter(s -> s.floorScan)
    ).apply(i, LandmarkStructure::new));

    final String kind;
    final int minRadius;
    final int maxRadius;
    final Optional<SummitSite> summit;
    final Optional<Integer> floorY;
    final Optional<Integer> floorScan;

    public LandmarkStructure(StructureSettings settings, String kind, int minRadius, int maxRadius, Optional<SummitSite> summit,
                             Optional<Integer> floorY, Optional<Integer> floorScan) {
        super(settings);
        this.kind = kind;
        this.minRadius = minRadius;
        this.maxRadius = maxRadius;
        this.summit = summit;
        this.floorY = floorY;
        this.floorScan = floorScan;
    }

    @Override
    public Optional<GenerationStub> findGenerationPoint(GenerationContext ctx) {
        LandmarkKind k = LandmarkKind.byId(kind);
        if (k == null) {
            return Optional.empty();
        }
        ChunkPos chunk = ctx.chunkPos();
        double r = Math.hypot(chunk.getMiddleBlockX(), chunk.getMiddleBlockZ());
        if (r < minRadius || r > maxRadius) {
            return Optional.empty();
        }
        ChunkGenerator gen = ctx.chunkGenerator();
        LevelHeightAccessor height = ctx.heightAccessor();
        RandomState noise = ctx.randomState();
        if (summit.isPresent()) {
            return onSummit(ctx, k, summit.get());
        }
        // A floor scan that finds no floor maps to empty, and the start gives up.
        Optional<Integer> under = floorY.isPresent() ? floorY
                : floorScan.map(top -> underRoof(gen.getBaseColumn(chunk.getMiddleBlockX(), chunk.getMiddleBlockZ(), height, noise),
                        top, gen.getSeaLevel(), Math.max(8, Math.min(k.above, 24))));
        if (floorScan.isPresent() && under.isEmpty()) {
            return Optional.empty();
        }
        if (under.isPresent()) {
            BlockPos origin = new BlockPos(chunk.getMiddleBlockX(), under.get(), chunk.getMiddleBlockZ());
            long seed = ctx.seed() ^ origin.asLong() * 0x9E3779B97F4A7C15L;
            Geography g = k.announce ? Places.of(gen, noise, height) : null;
            LandmarkPiece.Siting siting = g == null ? null : (id, o, own, draw) -> g.landmarkTitle(id, o.getX(), o.getZ(), own, draw);
            return Optional.of(new GenerationStub(origin, builder -> builder.addPiece(new LandmarkPiece(k, origin, seed, null, siting))));
        }
        // The Fathom's floor: the survey reads the generator's heights, which are wrong there (below); a boot found the
        // nearest of each place 5,000 to 19,000 blocks off (#3617). So a place there stands at its chunk's middle, on
        // the drawn floor, wherever that floor's own zone takes it.
        if (gen instanceof com.cybersicilian.exile_wilderness.world.sea.FathomGenerator) {
            int x = chunk.getMiddleBlockX();
            int z = chunk.getMiddleBlockZ();
            if (com.cybersicilian.exile_wilderness.world.sea.SeaDeeps.share(x, z)
                    < com.cybersicilian.exile_wilderness.world.sea.Zones.OPEN) {
                return Optional.empty(); // rock between basins: no need to read its tall column
            }
            // The floor as the abyss was drawn, not as the generator reports it: read one column at a time the
            // generator answers with the dimension's top over open water (a boot: mean y 11 where the floor was
            // drawn at -402), so nearly every start was judged in the midnight water and turned down.
            int floor = (int) Math.floor(com.cybersicilian.exile_wilderness.world.sea.SeaDeeps.fathomFloor(x, z));
            if (floor <= height.getMinBuildHeight() + 4 || !biomeHolds(ctx, x, floor + 1, z)) {
                return Optional.empty();
            }
            BlockPos origin = new BlockPos(x, floor + 1, z);
            long seed = ctx.seed() ^ origin.asLong() * 0x9E3779B97F4A7C15L;
            Geography g = k.announce ? Places.of(gen, noise, height) : null;
            LandmarkPiece.Siting siting = g == null ? null : (id, o, own, draw) -> g.landmarkTitle(id, o.getX(), o.getZ(), own, draw);
            return Optional.of(new GenerationStub(origin, builder -> builder.addPiece(new LandmarkPiece(k, origin, seed, null, siting))));
        }
        SiteSearch.Site site = SiteSurveys.landmark(ctx,k.reach,k.wetDepth,k.maxSlope,
                (x, floor, surface, z) -> biomeHolds(ctx, x, (k.seabed() ? floor : surface) + 1, z));
        if (site == null || site.surface() <= height.getMinBuildHeight() + 4) {
            return Optional.empty(); // no site, or no ground at all: the void between the End's islands (#3431)
        }
        // The survey gives the water's top where water stands. A kind that lies on the sea floor (a wreck, the Drowned
        // Quarter, the Sunk Bell) starts on the ground under it instead; before this they were laid on the surface.
        int top = k.seabed()
                ? gen.getFirstOccupiedHeight(site.x(), site.z(), Heightmap.Types.OCEAN_FLOOR_WG, height, noise)
                : site.surface();
        // Validate the selected site, not just the survey’s preliminary candidate check.
        if (k.seabed() && (SeaDeeps.share(site.x(), site.z()) > 0 || top < -44)) {
            return Optional.empty();
        }
        BlockPos origin = new BlockPos(site.x(), top + 1, site.z());
        long seed = ctx.seed() ^ origin.asLong() * 0x9E3779B97F4A7C15L;
        // Its title from where it stands (the region, peak or river it is in), when the world has named geography.
        Geography g = k.announce ? Places.of(ctx.chunkGenerator(), ctx.randomState(), ctx.heightAccessor()) : null;
        LandmarkPiece.Siting siting = g == null ? null : (id, o, own, draw) -> g.landmarkTitle(id, o.getX(), o.getZ(), own, draw);
        return Optional.of(new GenerationStub(origin, builder -> builder.addPiece(new LandmarkPiece(k, origin, seed, null, siting))));
    }

    /** Structure's own biome check of a start at this block, asked before the search instead of after it. */
    private static boolean biomeHolds(GenerationContext ctx, int x, int y, int z) {
        return ctx.validBiome().test(ctx.chunkGenerator().getBiomeSource().getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(y),
                QuartPos.fromBlock(z), ctx.randomState().sampler()));
    }

    /**
     * The height to stand on under a roof: reading down from top, the first solid, dry block above the sea (the Nether's
     * lava sea) with clear air over it; null when there is none. Returns the air block over the floor.
     */
    static Integer underRoof(NoiseColumn column, int top, int sea, int clear) {
        int air = 0;
        for (int y = top; y > sea; y--) {
            BlockState s = column.getBlock(y);
            if (s.isAir()) {
                air++;
            } else {
                if (air >= clear && s.getFluidState().isEmpty()) {
                    return y + 1;
                }
                air = 0;
            }
        }
        return null;
    }

    /** On the summit the chunk owns, titled with the peak's name ({summit} in its kind's sited titles). */
    private Optional<GenerationStub> onSummit(GenerationContext ctx, LandmarkKind k, SummitSite site) {
        SummitSite.Found found = site.find(ctx.chunkPos(), ctx.chunkGenerator(), ctx.heightAccessor(), ctx.randomState());
        if (found == null) {
            return Optional.empty();
        }
        BlockPos origin = new BlockPos(found.top().x(), found.top().y() + 1, found.top().z());
        long seed = ctx.seed() ^ origin.asLong() * 0x9E3779B97F4A7C15L;
        Geography g = k.announce ? Places.under(ctx.chunkGenerator(), ctx.randomState(), ctx.heightAccessor()) : null;
        LandmarkPiece.Siting siting = g == null ? null : (id, o, own, draw) -> {
            String peak = SummitSite.name(g, found.broad());
            Map<String, String> tokens = peak == null ? Map.of("name", own) : Map.of("name", own, "summit", peak);
            return g.landmarkTitle(id, o.getX(), o.getZ(), tokens, draw);
        };
        return Optional.of(new GenerationStub(origin, builder -> builder.addPiece(new LandmarkPiece(k, origin, seed, null, siting))));
    }

    @Override
    public StructureType<?> type() {
        return Landmarks.STRUCTURE.get();
    }
}

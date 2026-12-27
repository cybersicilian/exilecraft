package com.cybersicilian.exile_command.role.growth;

import com.mojang.serialization.Codec;
import com.cybersicilian.exile_core.world.gen.GradedSites;
import net.minecraft.core.BlockPos;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/**
 * {@code exile_command:settlement}: a settlement of one {@link Settlements.Size} on a town layout (#131, #2508). The
 * start draws a layout for its culture that suits the biome at the chunk's middle ({@link Blueprints#layoutFor}), plans
 * its first buildings on the ground there ({@link TownPlan}), and gives up where the hall finds no dry, fairly level
 * ground. {@code min_radius} and {@code max_radius} keep it inside a band of distance from the Foundry (hubs stay out of
 * the Wake and the Outlands); {@code act} is the latest act its first stages may need (the ledger act of their blocks,
 * Act 0 or 1 for every converted plan). {@code site} {@code cavern} lays it out on a cave floor in the deepslate instead,
 * in a chamber with a stair up to the ground ({@link CavernPiece}, #2661), on a spot scored for water, a crossing and
 * shelter and clear of other settlements' columns ({@link CavernSite}, its {@code cavern} settings). Where it stands is
 * the structure set's placement. A surface start stands on the best dry spot near the chunk's middle scored for water,
 * a crossing and a ruin ({@link SurfaceSite}, its {@code surface} settings, #2752). A cavern start also cuts its kit
 * into the hollow's walls (wall rooms and ledges, shelf farms, bridges) for the people drawn to lead it
 * ({@link CavernKitPiece}, #2759). {@code site} {@code sky} raises isles of its own in the open sky and lays the town
 * on it ({@link SkyCluster}, its {@code sky} settings, #3589): every building on its own isle ({@link SkyIslePiece}),
 * the isles joined by sky bridges ({@link SkyBridgePiece}), clear of the wild islands and the peaks ({@link SkySite}),
 * with a dock on the outermost as its gate, and wearing the settings' biome where the dimension paints.
 */
public final class SettlementStructure extends Structure implements com.cybersicilian.exile_core.world.gen.QuickSite,
        com.cybersicilian.exile_core.world.gen.PaintsBiome {
    public static final MapCodec<SettlementStructure> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            settingsCodec(i),
            Settlements.Size.CODEC.fieldOf("size").forGetter(s -> s.size),
            Codec.STRING.optionalFieldOf("culture", "settler").forGetter(s -> s.culture),
            Codec.INT.optionalFieldOf("min_radius", 0).forGetter(s -> s.minRadius),
            Codec.INT.optionalFieldOf("max_radius", Integer.MAX_VALUE).forGetter(s -> s.maxRadius),
            Codec.INT.optionalFieldOf("act", 1).forGetter(s -> s.act),
            Settlements.Site.CODEC.optionalFieldOf("site", Settlements.Site.SURFACE).forGetter(s -> s.site),
            CavernSite.Settings.CODEC.optionalFieldOf("cavern", CavernSite.Settings.DEFAULT).forGetter(s -> s.cavern),
            SurfaceSite.Settings.CODEC.optionalFieldOf("surface", SurfaceSite.Settings.DEFAULT).forGetter(s -> s.surface),
            SkySite.Settings.CODEC.optionalFieldOf("sky", SkySite.Settings.DEFAULT).forGetter(s -> s.sky),
            Codec.BOOL.optionalFieldOf("wayworks", false).forGetter(s -> s.wayworks)
    ).apply(i, SettlementStructure::new));

    /** A layer with a roof of its own keeps this much of the world's top whole: its bedrock roof (#2662). */
    static final int CEILING = 8;

    final Settlements.Size size;
    final String culture;
    final int minRadius, maxRadius, act;
    final Settlements.Site site;
    final CavernSite.Settings cavern;
    final SurfaceSite.Settings surface;
    final SkySite.Settings sky;
    /** How long a start waits for the host's Wayworks helper before it takes the library's town. */
    static final long WAIT_MILLIS = Long.getLong("exile.wayworks.wait", 15_000L);
    /** A whole Wayworks town on ground Wayworks levelled (#3488), in place of the planned town where it did. */
    final boolean wayworks;

    public SettlementStructure(StructureSettings settings, Settlements.Size size, String culture, int minRadius, int maxRadius,
                               int act, Settlements.Site site, CavernSite.Settings cavern, SurfaceSite.Settings surface,
                               SkySite.Settings sky, boolean wayworks) {
        super(settings);
        this.wayworks = wayworks;
        this.size = size;
        this.culture = culture;
        this.minRadius = minRadius;
        this.maxRadius = maxRadius;
        this.act = act;
        this.site = site;
        this.cavern = cavern;
        this.surface = surface;
        this.sky = sky;
    }

    /** A sky settlement's isle wears its settings' biome where the dimension paints (the Welkin's Sky Isle). */
    @Override
    public Optional<Holder<Biome>> paints() {
        return site == Settlements.Site.SKY ? sky.biome() : Optional.empty();
    }

    /** Its band of distance from the Foundry, the one test that needs no terrain. */
    @Override
    public boolean mayStand(int blockX, int blockZ) {
        double r = Math.hypot(blockX, blockZ);
        return r >= minRadius && r <= maxRadius;
    }

    @Override
    public Optional<GenerationStub> findGenerationPoint(GenerationContext ctx) {
        ChunkPos chunk = ctx.chunkPos();
        int mx = chunk.getMiddleBlockX(), mz = chunk.getMiddleBlockZ();
        if (!mayStand(mx, mz)) return Optional.empty();
        ChunkGenerator gen = ctx.chunkGenerator();
        LevelHeightAccessor height = ctx.heightAccessor();
        RandomState noise = ctx.randomState();
        if (site == Settlements.Site.SEA) return seaTown(ctx, mx, mz);
        int y = gen.getFirstOccupiedHeight(mx, mz, Heightmap.Types.WORLD_SURFACE_WG, height, noise);
        Holder<Biome> above = ctx.biomeSource().getNoiseBiome(QuartPos.fromBlock(mx), QuartPos.fromBlock(y), QuartPos.fromBlock(mz), noise.sampler());
        if (above.is(BiomeTags.IS_OCEAN) || above.is(BiomeTags.IS_RIVER) || (above.is(BiomeTags.IS_BEACH) && !(wayworks && GradedSites.terraces(gen)))) return Optional.empty();
        long seed = ctx.seed() ^ chunk.toLong() * 0x9E3779B97F4A7C15L;
        if (site == Settlements.Site.SKY) return skyTown(ctx, mx, mz, seed);
        boolean cavern = site == Settlements.Site.CAVERN;
        // The survey can fit ungraded shores and high ground too. Do not drop back to
        // the old planner just because the generator omitted a pad above the treeline.
        if (wayworks && !cavern && (GradedSites.terraces(gen) || GradedSites.graded(gen,mx,mz))) {
            return wayworksTown(ctx, mx, mz, y + 1);
        }
        // The world's history (Annal, #3194): a seat needs one size less, a ruin of history shelters like a ruin structure.
        SiteHistory.Mark history = SiteHistory.current().at(ctx.seed(), mx, mz);
        Settlements.Size needs = SiteScore.needsFor(size, history);
        boolean ruinOfHistory = history == SiteHistory.Mark.RUIN;
        // A cavern site: clear of every other settlement's column, on the best-scoring cave floor near the chunk's middle.
        Optional<SiteScore.Pick> pick = Optional.empty();
        CavernSite.Rock rock = cavern ? CavernSite.noise(gen, height, noise) : null;
        if (cavern) {
            if (SiteScore.near(ctx, this.cavern.clearOf(), this.cavern.clearChunks())) return Optional.empty();
            // A hub that carves its own ruin hall is sheltered by it (#2662); under a layer's own roof the band is read as it is.
            boolean shelter = ruinOfHistory || (size == Settlements.Size.HUB && this.cavern.ruinHall())
                    || SiteScore.near(ctx, this.cavern.shelterFrom(), SiteScore.SHELTER_CHUNKS);
            pick = CavernSite.choose(rock, mx, mz, Math.max(height.getMinBuildHeight() + 8, this.cavern.minFloor()),
                    (gx, gz) -> Math.min(this.cavern.maxFloor(), keep(gen, height, noise, gx, gz) - (this.cavern.ceiling() ? 0 : CavernPiece.ROOF)),
                    needs, shelter);
            if (pick.isEmpty()) return Optional.empty();
        } else if (com.cybersicilian.exile_core.world.gen.GradedSites.graded(gen, mx, mz)) {
            // Wayworks levelled this start's ground before it generated (#3488): the chunk's middle is dry and level,
            // with no search. (Reading y above computed the pad's level, which the check needs.)
            pick = Optional.of(new SiteScore.Pick(mx, mz, y + 1, new SiteScore.Score(false, false, false)));
        } else {
            // A surface site: the best-scoring dry spot near the chunk's middle for water, a crossing and a ruin (#2752).
            pick = SurfaceSite.choose(SurfaceSite.noise(gen, height, noise, ctx.biomeSource()), mx, mz, needs,
                    ruinOfHistory || SiteScore.near(ctx, this.surface.shelterFrom(), this.surface.shelterChunks()));
            if (pick.isEmpty()) return Optional.empty();
        }
        int floor = pick.map(SiteScore.Pick::floor).orElse(0);
        int x = pick.map(SiteScore.Pick::x).orElse(mx), z = pick.map(SiteScore.Pick::z).orElse(mz);
        // A cavern town's layout suits the cave's own biome (dripstone, lush caves), a surface town's the ground's.
        Holder<Biome> biome = cavern ? ctx.biomeSource().getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(floor),
                QuartPos.fromBlock(z), noise.sampler()) : ctx.biomeSource().getNoiseBiome(QuartPos.fromBlock(x),
                QuartPos.fromBlock(floor), QuartPos.fromBlock(z), noise.sampler());
        Optional<Blueprints.Layout> layout = Blueprints.INSTANCE.layoutFor(culture, Blueprints.biome(biome), seed);
        if (layout.isEmpty()) return Optional.empty();
        // A cavern's lots stand on its chamber's paved floor, each building under what the chamber may not cut (#2847).
        TownPlan.Ground ground = cavern ? CavernSite.ground(floor, (gx, gz) -> keep(gen, height, noise, gx, gz)) : new TownPlan.Ground() {
            @Override
            public int surface(int gx, int gz) {
                return gen.getFirstOccupiedHeight(gx, gz, Heightmap.Types.WORLD_SURFACE_WG, height, noise) + 1;
            }

            @Override
            public boolean wet(int gx, int gz) {
                return gen.getFirstOccupiedHeight(gx, gz, Heightmap.Types.OCEAN_FLOOR_WG, height, noise)
                        < gen.getFirstOccupiedHeight(gx, gz, Heightmap.Types.WORLD_SURFACE_WG, height, noise);
            }
        };
        TownPlan.Plan plan = TownPlan.layout(layout.get(), size, x, z, act, seed, Blueprints.INSTANCE::get, ground);
        List<TownPlan.Lot> lots = plan.lots();
        if (lots.isEmpty()) return Optional.empty();
        Blueprints.Layout chosen = layout.get();
        List<SettlementPiece> buildings = new ArrayList<>();
        // The Town Ledger stands in the style's Town Hall room when one was laid out (it brings its own); else on the hall.
        boolean room = lots.stream().anyMatch(l -> TownPlan.townHall(l.blueprint()));
        for (int i = 0; i < lots.size(); i++) buildings.add(new SettlementPiece(lots.get(i), i == 0, chosen.id(), size, cavern, !room));
        // The streets wear to a path as they generate and are drawn as the town's roads at founding (#2808); a cavern's
        // wear into its chamber's floor after the hollow is cut (#2816), and are drawn too, growth lining them there (#2826).
        Optional<StreetPiece> streets = plan.streets().isEmpty() ? Optional.empty()
                : Optional.of(new StreetPiece(plan.streets(), cavern ? floor : lots.get(0).middle().getY(), cavern));
        // The hollow is cut before the buildings stand in it: pieces lay out in the order they were added.
        List<CavernPiece> hollow = cavern ? CavernPiece.hollow(buildings, x, z, floor, CavernSite.span(size),
                size == Settlements.Size.HUB, pick.get().score().marks(), this.cavern, gen, height, noise) : List.of();
        // The kit (#2759): wall rooms, ledges, shelf farms and bridges, dressed for the people drawn to lead the town.
        List<CavernKitPiece> kit = cavern ? CavernKitPiece.plan(hollow, buildings, size,
                DeepPeoples.lead(pick.get().score().marks(), size, seed), rock, seed) : List.of();
        return Optional.of(new GenerationStub(lots.get(0).middle(), builder -> {
            hollow.forEach(builder::addPiece);
            kit.forEach(builder::addPiece);
            buildings.forEach(builder::addPiece);
            streets.ifPresent(builder::addPiece);
        }));
    }

    /** Sea sites are restricted to the Fathom biome source; every sampled floor must support the hold. */
    private Optional<GenerationStub> seaTown(GenerationContext ctx, int x, int z) {
        if (!ctx.biomeSource().getClass().getName().equals(
                "com.cybersicilian.exile_wilderness.world.sea.FathomBiomes")) return Optional.empty();
        if (size != Settlements.Size.HUB &&
                com.cybersicilian.exile.rules.sea.HoldReservation.near(x, z, 160)) return Optional.empty();
        int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE;
        for (int dx = -24; dx <= 24; dx += 24) for (int dz = -24; dz <= 24; dz += 24) {
            int floor = ctx.chunkGenerator().getFirstOccupiedHeight(x + dx, z + dz,
                    Heightmap.Types.OCEAN_FLOOR_WG, ctx.heightAccessor(), ctx.randomState());
            low = Math.min(low, floor);
            high = Math.max(high, floor);
        }
        if (low < -469 || high > -100 || high - low > 20) return Optional.empty();
        BlockPos at = new BlockPos(x, high + 3, z);
        SeaHoldPiece hold = new SeaHoldPiece(at, size == Settlements.Size.HUB);
        return Optional.of(new GenerationStub(at, builder -> builder.addPiece(hold)));
    }

    /**
     * A sky settlement (#3589, docs/sky-cities.md): a clear spot of sky near the chunk's middle ({@link SkySite#spot}),
     * a level over the ground under it ({@link SkySite#floor}), the town planned on level ground there, and then set
     * out as a cluster ({@link SkyCluster}): the buildings shared out over isles, garden isles added, the isles set
     * out in one of four forms and joined by sky bridges, the outermost built one keeping the dock. The isles are laid first, then the bridges, then the
     * buildings on the isles' level tops (which need no groundwork, as on a cavern's floor). The bridges are its
     * streets: none is worn.
     */
    private Optional<GenerationStub> skyTown(GenerationContext ctx, int mx, int mz, long seed) {
        ChunkGenerator gen = ctx.chunkGenerator();
        LevelHeightAccessor height = ctx.heightAccessor();
        RandomState noise = ctx.randomState();
        // The wild islands' starts are chunk middles. clear_blocks keeps the hall's isle well off them; the cluster is
        // then checked isle by isle (below), so a long town fits where its own shape does.
        List<int[]> wild = SkySite.starts(ctx, sky.clearOf(), sky.reach() + SkyCluster.SPREAD + SkyCluster.WILD);
        Optional<int[]> spot = SkySite.spot(mx, mz, sky.reach(), sky.clearBlocks(), wild);
        if (spot.isEmpty()) return Optional.empty();
        int x = spot.get()[0], z = spot.get()[1];
        // Planned at the band's lowest level first, and only a plan that clears the wild islands has the ground under
        // it read: a column's height is a whole noise column, and a search (locate, a map) tries many starts.
        int planned = sky.minLevel();
        // Its layout suits the biome the isles will wear, not the cold sky they are raised in.
        Holder<Biome> biome = sky.biome().orElseGet(() -> ctx.biomeSource().getNoiseBiome(QuartPos.fromBlock(x),
                QuartPos.fromBlock(planned), QuartPos.fromBlock(z), noise.sampler()));
        Optional<Blueprints.Layout> layout = Blueprints.INSTANCE.layoutFor(culture, Blueprints.biome(biome), seed, SkySite.styles(sky.styles(), seed));
        if (layout.isEmpty()) return Optional.empty();
        List<TownPlan.Lot> lots = TownPlan.layout(layout.get(), size, x, z, act, seed, Blueprints.INSTANCE::get, TownPlan.flat(planned)).lots();
        if (lots.isEmpty()) return Optional.empty();
        boolean room = lots.stream().anyMatch(l -> TownPlan.townHall(l.blueprint()));
        Blueprints.Layout chosen = layout.get();
        List<int[]> rects = new ArrayList<>();
        for (TownPlan.Lot lot : lots) {
            var box = new SettlementPiece(lot, false, chosen.id(), size, true, false).getBoundingBox();
            rects.add(new int[] {box.minX(), box.minZ(), box.maxX(), box.maxZ()});
        }
        SkyCluster.Plan low = SkyCluster.plan(rects, sky.margin(), sky.radius(), sky.depth(), planned, seed, sky.gardens());
        if (!low.clearOf(wild, SkyCluster.WILD)) return Optional.empty();
        // The cluster's isles stand up to SkyCluster.DROP under the hall's, and reach up to SkyCluster.SPREAD from it.
        java.util.OptionalInt level = SkySite.floor(sky, seed, x, z, low.reach(), SkyIsle.deepest(sky.depth()) + SkyCluster.DROP,
                (gx, gz) -> gen.getFirstOccupiedHeight(gx, gz, Heightmap.Types.WORLD_SURFACE_WG, height, noise));
        if (level.isEmpty()) return Optional.empty();
        int lift = level.getAsInt() - planned;
        SkyCluster.Plan cluster = low.raised(lift).shaped(com.cybersicilian.exile_core.world.gen.WayworksRelief.land(ctx.seed()));
        List<SkyIslePiece> isles = new ArrayList<>();
        List<SettlementPiece> buildings = new ArrayList<>();
        for (int i = 0; i < lots.size(); i++) {
            SkyCluster.Part part = cluster.parts().get(i);
            TownPlan.Lot lot = lots.get(i);
            TownPlan.Lot moved = new TownPlan.Lot(lot.blueprint(), lot.variant(), lot.stage(),
                    lot.origin().offset(part.dx(), part.dy() + lift, part.dz()), lot.rotation(), lot.tier());
            buildings.add(new SettlementPiece(moved, i == 0, chosen.id(), size, true, !room));
        }
        for (int i = 0; i < cluster.isles().size(); i++) {
            isles.add(new SkyIslePiece(cluster.isles().get(i), sky.palette(), sky.dock(),
                    i == cluster.dock() ? net.minecraft.core.Direction.from2DDataValue(cluster.side()) : null,
                    cluster.ledges().get(i), cluster.roost() == i, cluster.reliefs().get(i), ctx.seed()));
        }
        BlockPos hall = buildings.get(0).middle();
        return Optional.of(new GenerationStub(hall, builder -> {
            // The hall's isle is the first piece, so a search points at it. A bridge's ends lie over its isles' rims.
            isles.forEach(builder::addPiece);
            for (SkyBridge bridge : cluster.bridges()) builder.addPiece(new SkyBridgePiece(bridge, sky.dock()));
            buildings.forEach(builder::addPiece);
        }));
    }

    /**
     * A Wayworks town on the ground Wayworks levelled for this start, its tradition the region's (one per 512-block
     * cell, from the seed, among those at home in the biome's material region; #3630), turned at random.
     */
    private Optional<GenerationStub> wayworksTown(GenerationContext ctx, int x, int z, int floor) {
        String tradition = com.cybersicilian.exile_core.world.gen.WayworksTowns.tradition(ctx.chunkGenerator(),
                ctx.heightAccessor(), ctx.randomState(), ctx.seed(), x, z);
        // Planned for this start by the host's Wayworks helper when it has one (usually already, from the prefetch
        // around players); else the compiled library's towns of this size and tradition.
        long townSeed = com.cybersicilian.exile_core.world.gen.WayworksTowns.seed(ctx.seed(), x >> 4, z >> 4);
        var id = com.cybersicilian.exile_core.world.gen.WayworksTowns.town(size.getSerializedName(), tradition, townSeed, WAIT_MILLIS)
                .orElse(WayworksTownPiece.template(size, tradition, townSeed));
        var templates = ctx.structureTemplateManager();
        var template = templates.get(id).orElse(null);
        if (template == null) return Optional.empty();
        // The template's ground is dirt under grass at its base: the grass sits where the land's top block was.
        BlockPos centre = new BlockPos(x, floor - 2, z);
        BlockPos pos = com.cybersicilian.exile_core.world.gen.ClearedTemplatePiece.origin(template.getSize(), centre);
        var rotation = net.minecraft.world.level.block.Rotation.getRandom(ctx.random());
        var piece = new WayworksTownPiece(templates,id,pos,rotation,size);
        if (!piece.followLand(ctx)) return Optional.empty();
        return Optional.of(new GenerationStub(centre, builder -> builder.addPiece(piece)));
    }

    /**
     * The lowest block over a cavern town's column that its chamber must leave whole: under a layer's own roof
     * ({@link CavernSite.Settings#ceiling}) the band {@link #CEILING} under the world's top, where the layer's bedrock
     * lies; else the ground over it. The site's floor is chosen {@link CavernPiece#ROOF} under the ground (#2661).
     */
    private int keep(ChunkGenerator gen, LevelHeightAccessor height, RandomState noise, int x, int z) {
        return cavern.ceiling() ? height.getMaxBuildHeight() - CEILING
                : gen.getFirstOccupiedHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, height, noise);
    }

    @Override
    public StructureType<?> type() {
        return Settlements.STRUCTURE.get();
    }
}

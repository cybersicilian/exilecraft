package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.town.RoadGrade;
import com.cybersicilian.exile_commons.town.Route;
import com.cybersicilian.exile_commons.town.RoutePlanner;
import com.cybersicilian.exile_commons.town.Transport;
import com.cybersicilian.exile.rules.world.SurfaceMetric;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.world.update.WorldUpdates;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Town roads in the world (Ian, 1 Dec 2026: Via Romana is the road system, towns build onto it and traders walk it).
 * Every link gets a {@link Route} that bends round hills and lakes and wanders like a walked road
 * ({@link RoutePlanner}, planned once off the server thread from the world's terrain generator, so no chunk loads,
 * with lengths counted on the ground the map stands for: {@code ExileServices.surface});
 * as {@link Transport} lays a road, this paves the route three blocks wide in the chunks that are loaded (gaps fill
 * when their chunks next load), with plank bridges over water; a finished road is charted on the {@link #network}
 * with a signpost at each town; and a road a player charted between two towns makes their link a road at once, with
 * our signpost (a coach stop) put up at each town end as it loads, a signal fire on hay beside it ({@link GateFires},
 * #1489). A trail, before any road, wears a footpath one block wide along its route (#2699): so a steading or hamlet
 * in reach of a town has a way to it you can see. Each
 * route is read for open sea as it is planned ({@link RoutePlanner#crossesSea}, #1950): a link across the sea is a sea
 * lane, which boats carry and nobody paves.
 * Runs from {@link DailyTick} once a minute and after each day.
 */
public final class RoadWorks {
    /** The road network; Via Romana's when it is loaded ({@code compat/ViaRomanaRoads}). */
    public static RoadNetwork network = RoadNetwork.NONE;
    /** Whether recent attacks along the route make the work dangerous (Legends' Road Agent). */
    public static volatile java.util.function.BiPredicate<ServerLevel, Route> feared = (level, route) -> false;
    /** Where a town's roads end: its centre, or a cavern town's mouth (Exile Command's {@code SettlementHubs}, #2661). */
    public static volatile java.util.function.Function<SettlementData.Town, BlockPos> gate = t -> t.center;
    /** How near a town's centre a charted road must start to count as reaching the town. */
    static final int REACH = 48;
    /** Route points paved per pass across the server, so a long road never stalls a tick. */
    static final int PAVE_BUDGET = 64;
    /** A bridge deck where the road crosses water: Via Romana counts planks as road. */
    static final BlockState DECK = Blocks.SPRUCE_PLANKS.defaultBlockState();
    /** Routes being planned and read for open sea, by link; picked up on a later pass. */
    private static final java.util.Map<String, java.util.concurrent.CompletableFuture<Survey>> PLANNING =
            new java.util.concurrent.ConcurrentHashMap<>();

    /** A link's route, whether it crosses open sea, and its ground (#2206). */
    private record Survey(Route route, boolean sea, Transport.Relief relief) {
    }

    private RoadWorks() {
    }

    /** One pass over every link: give it a route, take in roads players charted, pave, and chart finished roads. */
    public static void tend(MinecraftServer server, SettlementData data) {
        int budget = PAVE_BUDGET;
        for (Transport.Link link : data.links()) {
            Optional<SettlementData.Town> a = data.town(link.a), b = data.town(link.b);
            if (a.isEmpty() || b.isEmpty() || !a.get().dimension.equals(b.get().dimension)) continue;
            Optional<ServerLevel> level = DailyTick.level(server, a.get().dimension);
            if (level.isEmpty()) continue;
            budget -= tend(level.get(), link, a.get(), b.get(), budget);
            data.setDirty();
        }
    }

    private static int tend(ServerLevel level, Transport.Link link, SettlementData.Town a, SettlementData.Town b,
                            int budget) {
        boolean unread = link.route == null || !link.surveyed && !link.charted; // routes planned before #1950 too
        if (unread && !plan(level, link, a, b)) return 0;
        if (!link.charted && link.built.ordinal() <= Transport.Kind.ROAD.ordinal()) {
            network.chartedBetween(level, a.center, b.center, REACH).ifPresent(r -> Transport.charted(link, r));
        }
        int paved = pave(level, link, a, b, budget);
        paved += wear(level, link, budget - paved);
        if (!link.charted && link.built == Transport.Kind.ROAD && link.paved.cardinality() >= link.route.size()) {
            chart(level, link, a, b);
        } else if (link.charted && (link.signA == Transport.Link.NO_SIGN || link.signB == Transport.Link.NO_SIGN)) {
            signposts(level, link, a, b); // a player charted it: only ours are charted with both signposts up
        }
        if (link.signA != Transport.Link.NO_SIGN) GateFires.tend(level, BlockPos.of(link.signA)); // the towns keep their gate fires
        if (link.signB != Transport.Link.NO_SIGN) GateFires.tend(level, BlockPos.of(link.signB));
        return paved;
    }

    /**
     * Starts or collects the link's route plan and its survey for open sea. True once {@link Transport.Link#route} is
     * set and read. The planner reads the terrain generator's base heights (thread-safe noise, no chunks), so it
     * ignores player builds; paving skips what it can't pave. A route planned before the survey existed is kept and
     * only read.
     */
    private static boolean plan(ServerLevel level, Transport.Link link, SettlementData.Town a, SettlementData.Town b) {
        String key = link.a + "|" + link.b;
        java.util.concurrent.CompletableFuture<Survey> job = PLANNING.get(key);
        if (job == null) {
            var gen = level.getChunkSource().getGenerator();
            var noise = level.getChunkSource().randomState();
            RoutePlanner.Terrain ground = new RoutePlanner.Terrain() {
                @Override
                public int height(int x, int z) {
                    return gen.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, noise);
                }

                @Override
                public boolean water(int x, int z) {
                    return gen.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, noise) > height(x, z);
                }
            };
            long seed = level.getSeed() ^ key.hashCode();
            BlockPos ga = gate.apply(a), gb = gate.apply(b);
            int ax = ga.getX(), az = ga.getZ(), bx = gb.getX(), bz = gb.getZ();
            SurfaceMetric metric = ExileServices.surface(level.dimension().location().toString());
            Route known = link.route;
            PLANNING.put(key, java.util.concurrent.CompletableFuture.supplyAsync(() -> {
                Route r = known != null ? known : RoutePlanner.plan(ax, az, bx, bz, ground, metric, seed);
                int[] relief = new int[r.size()];
                for (int i = 0; i < relief.length; i++) relief[i] = ground.height(r.x(i), r.z(i));
                return new Survey(r, RoutePlanner.crossesSea(r, ground), Transport.relief(r, relief));
            }, net.minecraft.Util.backgroundExecutor())
                    .exceptionally(e -> new Survey(known != null ? known : Route.straight(ax, az, bx, bz), false,
                            Transport.Relief.FLAT)));
            return false;
        }
        if (!job.isDone()) return false;
        PLANNING.remove(key);
        Survey survey = job.join();
        link.route = survey.route();
        link.sea = survey.sea() && !link.charted;
        link.terrain = survey.relief().terrain();
        link.pass = survey.relief().pass();
        link.surveyed = true;
        return true;
    }

    /** Index past the last route point the road should reach today: all of it once built, else as far as laid. */
    static int target(Transport.Link link) {
        if (link.sea) return 0; // a sea lane: nothing is laid over the water (#1950)
        if (link.built == Transport.Kind.ROAD) return link.route.size();
        if (link.building != Transport.Kind.ROAD || link.laid <= 0) return 0;
        return link.route.pointBefore(link.progress()) + 1;
    }

    private static int pave(ServerLevel level, Transport.Link link, SettlementData.Town a, SettlementData.Town b,
                            int budget) {
        int done = 0;
        int end = target(link);
        for (int i = link.paved.nextClearBit(0); i < end && done < budget; i = link.paved.nextClearBit(i + 1)) {
            int nx = i + 1 < link.route.size() ? i + 1 : i;
            // Include both verges. Reading the height next to a chunk boundary must not load a neighbour.
            int ax = link.route.x(i), az = link.route.z(i), bx = link.route.x(nx), bz = link.route.z(nx);
            int wz = Math.abs(bx - ax) >= Math.abs(bz - az) ? 1 : 0, wx = 1 - wz;
            if (!level.hasChunksAt(Math.min(ax, bx) - wx, Math.min(az, bz) - wz,
                    Math.max(ax, bx) + wx, Math.max(az, bz) + wz)) continue;
            if (link.grade == null) {
                link.grade = RoadGrade.choose(a.settlement.riches(DailyTick.goods), b.settlement.riches(DailyTick.goods),
                        a.settlement.safetyWithGuards(), b.settlement.safetyWithGuards(),
                        link.terrain, link.pass, link.trunk, a.capital || b.capital, feared.test(level, link.route));
            }
            paveSegment(level, ax, az, bx, bz, link.grade);
            link.paved.set(i);
            heights(link)[i] = ground(level, link.route.x(i), link.route.z(i));
            done++;
        }
        return done;
    }

    /**
     * Wears the trail's footpath (#2699): on a link that is still a trail, each route point whose chunks are loaded gets
     * a dirt path one block wide to the next point, over grass and soil only (no paths on sand, stone or water). A
     * road paved later lays its own surface over it.
     */
    private static int wear(ServerLevel level, Transport.Link link, int budget) {
        if (link.sea || link.built != Transport.Kind.TRAIL || link.route == null) return 0;
        int done = 0;
        for (int i = link.worn.nextClearBit(0); i < link.route.size() && done < budget; i = link.worn.nextClearBit(i + 1)) {
            int nx = i + 1 < link.route.size() ? i + 1 : i;
            if (!loaded(level, link.route.x(i), link.route.z(i)) || !loaded(level, link.route.x(nx), link.route.z(nx))) continue;
            wearSegment(level, link.route.x(i), link.route.z(i), link.route.x(nx), link.route.z(nx));
            link.worn.set(i);
            done++;
        }
        return done;
    }

    private static void wearSegment(ServerLevel level, int ax, int az, int bx, int bz) {
        int steps = Math.max(1, Math.max(Math.abs(bx - ax), Math.abs(bz - az)));
        for (int s = 0; s <= steps; s++) {
            int x = ax + Math.round((float) (bx - ax) * s / steps), z = az + Math.round((float) (bz - az) * s / steps);
            BlockPos ground = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1, z);
            // The trail rule a generated street shares (Exile Core's Trodden, #2816): soil only, never under water.
            if (com.cybersicilian.exile_core.world.Trodden.wear(level, ground, false, Block.UPDATE_ALL)) {
                WorldUpdates.settle(level.getChunkAt(ground)); // worn by feet, so a world update never regenerates it (#1563)
            }
        }
    }

    /** Three blocks wide from one route point to the next: paving over soil, sand and gravel, a deck over water. */
    private static void paveSegment(ServerLevel level, int ax, int az, int bx, int bz, RoadGrade grade) {
        BlockState road = RoadSurfaces.town(grade);
        BlockState verge = grade == RoadGrade.GRAVEL ? RoadSurfaces.bare() : road;
        int steps = Math.max(1, Math.max(Math.abs(bx - ax), Math.abs(bz - az)));
        boolean alongX = Math.abs(bx - ax) >= Math.abs(bz - az);
        for (int s = 0; s <= steps; s++) {
            int x = ax + Math.round((float) (bx - ax) * s / steps), z = az + Math.round((float) (bz - az) * s / steps);
            for (int w = -1; w <= 1; w++) {
                int px = alongX ? x : x + w, pz = alongX ? z + w : z;
                BlockPos ground = new BlockPos(px, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, px, pz) - 1, pz);
                WorldUpdates.settle(level.getChunkAt(ground)); // built on, so a world update never regenerates it (#1563)
                BlockState top = level.getBlockState(ground);
                if (top.getBlock() instanceof LiquidBlock && top.getFluidState().is(FluidTags.WATER)) { // still or running
                    level.setBlock(ground, DECK, Block.UPDATE_ALL); // a bridge at the water's surface
                    continue;
                }
                if (!paveable(top)) continue;
                BlockPos above = ground.above();
                BlockState over = level.getBlockState(above);
                if (!over.isAir() && !over.canBeReplaced()) continue;
                if (!over.isAir()) level.setBlock(above, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                // A cart track has packed earth verges. Keep the full bridge deck even on a poor road.
                level.setBlock(ground, w == 0 ? road : verge, Block.UPDATE_ALL);
            }
        }
    }

    static boolean paveable(BlockState state) {
        return state.is(BlockTags.DIRT) || state.is(BlockTags.SAND) || state.is(Blocks.GRAVEL) || state.is(Blocks.DIRT_PATH);
    }

    /**
     * The standard surface for district roads (#2446): the town material's road in the
     * shared surface table the player's road tamper reads too ({@link RoadSurfaces#town}, #1465), Macaw's cobblestone
     * paving as shipped (stone, which the builders pay for).
     */
    public static BlockState surface() {
        return RoadSurfaces.town();
    }

    /** The link's height per route point, made (all unread) when first asked for. */
    static int[] heights(Transport.Link link) {
        if (link.heights == null || link.heights.length != link.route.size()) {
            link.heights = new int[link.route.size()];
            java.util.Arrays.fill(link.heights, Transport.Link.NO_HEIGHT);
        }
        return link.heights;
    }

    private static int ground(ServerLevel level, int x, int z) {
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
    }

    private static boolean loaded(ServerLevel level, int x, int z) {
        return level.isLoaded(new BlockPos(x, 0, z));
    }

    /**
     * Charts the finished road, with a signpost at each end naming the town it stands in. Each end's signpost goes up
     * when that end is loaded, and each point's height is read when its chunk is (paving reads it too), so the road is
     * charted once both are known, never needing both towns loaded at once (2026-12-05: they are a road's length
     * apart, more than any one player's view).
     */
    private static void chart(ServerLevel level, Transport.Link link, SettlementData.Town a, SettlementData.Town b) {
        Route r = link.route;
        int[] h = heights(link);
        int last = r.size() - 1;
        signposts(level, link, a, b);
        boolean known = true;
        for (int i = 0; i <= last; i++) {
            if (h[i] != Transport.Link.NO_HEIGHT) continue;
            if (loaded(level, r.x(i), r.z(i))) h[i] = ground(level, r.x(i), r.z(i));
            else known = false;
        }
        if (!known || link.signA == Transport.Link.NO_SIGN || link.signB == Transport.Link.NO_SIGN) return;
        List<BlockPos> points = new ArrayList<>(r.size());
        for (int i = 0; i <= last; i++) points.add(new BlockPos(r.x(i), h[i], r.z(i)));
        Transport.relieve(link, h); // the road as built, every height read
        network.chart(level, points, new RoadNetwork.End(a.settlement.name, BlockPos.of(link.signA)),
                new RoadNetwork.End(b.settlement.name, BlockPos.of(link.signB)));
        link.charted = true;
    }

    /**
     * Puts up whichever of the road's two signposts is missing, each when its end is loaded: a road the towns built as
     * it is charted, and a road a player charted between two towns the next time each town end loads, so it is a
     * coach stop too ({@link Coaches}, #2330). The route runs from town a's end.
     */
    private static void signposts(ServerLevel level, Transport.Link link, SettlementData.Town a,
                                  SettlementData.Town b) {
        Route r = link.route;
        int last = r.size() - 1;
        if (link.signA == Transport.Link.NO_SIGN && loaded(level, r.x(0), r.z(0))) {
            BlockPos end = new BlockPos(r.x(0), ground(level, r.x(0), r.z(0)), r.z(0));
            link.signA = signpost(level, end, a.settlement.name).map(BlockPos::asLong).orElse(Transport.Link.NO_SIGN);
            if (link.signA != Transport.Link.NO_SIGN) GateFires.raise(level, BlockPos.of(link.signA), end); // #1489
        }
        if (link.signB == Transport.Link.NO_SIGN && loaded(level, r.x(last), r.z(last))) {
            BlockPos end = new BlockPos(r.x(last), ground(level, r.x(last), r.z(last)), r.z(last));
            link.signB = signpost(level, end, b.settlement.name).map(BlockPos::asLong).orElse(Transport.Link.NO_SIGN);
            if (link.signB != Transport.Link.NO_SIGN) GateFires.raise(level, BlockPos.of(link.signB), end);
        }
    }

    /** A standing sign beside the road's end point, with the town's name on it. */
    public static Optional<BlockPos> signpost(ServerLevel level, BlockPos end, String town) {
        for (BlockPos at : List.of(end.east(2), end.west(2), end.north(2), end.south(2))) {
            if (!loaded(level, at.getX(), at.getZ())) continue;
            BlockPos ground = new BlockPos(at.getX(), level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ()), at.getZ());
            if (!level.getBlockState(ground).isAir() || !level.getBlockState(ground.below()).isSolid()) continue;
            int facing = Math.floorMod(Math.round((float) Math.toDegrees(Math.atan2(end.getX() - ground.getX(),
                    ground.getZ() - end.getZ())) / 22.5f), 16);
            level.setBlock(ground, Blocks.SPRUCE_SIGN.defaultBlockState().setValue(StandingSignBlock.ROTATION, facing),
                    Block.UPDATE_ALL);
            if (level.getBlockEntity(ground) instanceof SignBlockEntity sign) {
                sign.setText(sign.getFrontText().setMessage(1, Component.literal(town)), true);
                sign.setChanged();
            }
            return Optional.of(ground);
        }
        return Optional.empty();
    }
}

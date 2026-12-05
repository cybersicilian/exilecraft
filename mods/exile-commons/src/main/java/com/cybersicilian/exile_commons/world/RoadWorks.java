package com.cybersicilian.exile_commons.world;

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
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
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
 * with a signpost at each town; and a road a player charted between two towns makes their link a road at once. Each
 * route is read for open sea as it is planned ({@link RoutePlanner#crossesSea}, #1950): a link across the sea is a sea
 * lane, which boats carry and nobody paves.
 * Runs from {@link DailyTick} once a minute and after each day.
 */
public final class RoadWorks {
    /** The road network; Via Romana's when it is loaded ({@code compat/ViaRomanaRoads}). */
    public static RoadNetwork network = RoadNetwork.NONE;
    /** How near a town's centre a charted road must start to count as reaching the town. */
    static final int REACH = 48;
    /** Route points paved per pass across the server, so a long road never stalls a tick. */
    static final int PAVE_BUDGET = 64;
    /** The road surface: Macaw's cobblestone paving (stone, which the builders pay for), or a dirt path without it. */
    static final ResourceLocation SURFACE = ResourceLocation.parse("mcwpaths:cobblestone_square_paving");
    /** A bridge deck where the road crosses water: Via Romana counts planks as road. */
    static final BlockState DECK = Blocks.SPRUCE_PLANKS.defaultBlockState();
    /** Routes being planned and read for open sea, by link; picked up on a later pass. */
    private static final java.util.Map<String, java.util.concurrent.CompletableFuture<Survey>> PLANNING =
            new java.util.concurrent.ConcurrentHashMap<>();

    /** A link's route and whether it crosses open sea. */
    private record Survey(Route route, boolean sea) {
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
        int paved = pave(level, link, budget);
        if (!link.charted && link.built == Transport.Kind.ROAD && link.paved.cardinality() >= link.route.size()) {
            chart(level, link, a, b);
        }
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
            int ax = a.center.getX(), az = a.center.getZ(), bx = b.center.getX(), bz = b.center.getZ();
            SurfaceMetric metric = ExileServices.surface(level.dimension().location().toString());
            Route known = link.route;
            PLANNING.put(key, java.util.concurrent.CompletableFuture.supplyAsync(() -> {
                Route r = known != null ? known : RoutePlanner.plan(ax, az, bx, bz, ground, metric, seed);
                return new Survey(r, RoutePlanner.crossesSea(r, ground));
            }, net.minecraft.Util.backgroundExecutor())
                    .exceptionally(e -> new Survey(known != null ? known : Route.straight(ax, az, bx, bz), false)));
            return false;
        }
        if (!job.isDone()) return false;
        PLANNING.remove(key);
        Survey survey = job.join();
        link.route = survey.route();
        link.sea = survey.sea() && !link.charted;
        link.surveyed = true;
        return true;
    }

    /** Index past the last route point the road should reach today: all of it once built, else as far as laid. */
    static int target(Transport.Link link) {
        if (link.sea) return 0; // a sea lane: nothing is laid over the water (#1950)
        if (link.built == Transport.Kind.ROAD) return link.route.size();
        if (link.building != Transport.Kind.ROAD) return 0;
        return link.route.pointBefore(link.progress()) + 1;
    }

    private static int pave(ServerLevel level, Transport.Link link, int budget) {
        int done = 0;
        int end = target(link);
        for (int i = link.paved.nextClearBit(0); i < end && done < budget; i = link.paved.nextClearBit(i + 1)) {
            int nx = i + 1 < link.route.size() ? i + 1 : i;
            if (!level.isLoaded(new BlockPos(link.route.x(i), 0, link.route.z(i)))
                    || !level.isLoaded(new BlockPos(link.route.x(nx), 0, link.route.z(nx)))) continue;
            paveSegment(level, link.route.x(i), link.route.z(i), link.route.x(nx), link.route.z(nx));
            link.paved.set(i);
            done++;
        }
        return done;
    }

    /** Three blocks wide from one route point to the next: paving over soil, sand and gravel, a deck over water. */
    private static void paveSegment(ServerLevel level, int ax, int az, int bx, int bz) {
        BlockState road = surface();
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
                level.setBlock(ground, road, Block.UPDATE_ALL);
            }
        }
    }

    static boolean paveable(BlockState state) {
        return state.is(BlockTags.DIRT) || state.is(BlockTags.SAND) || state.is(Blocks.GRAVEL) || state.is(Blocks.DIRT_PATH);
    }

    private static BlockState surface() {
        return BuiltInRegistries.BLOCK.getOptional(SURFACE).map(Block::defaultBlockState)
                .orElse(Blocks.DIRT_PATH.defaultBlockState());
    }

    /** Charts the finished road, with a signpost at each end naming the town it stands in. */
    private static void chart(ServerLevel level, Transport.Link link, SettlementData.Town a, SettlementData.Town b) {
        Route r = link.route;
        if (!level.isLoaded(new BlockPos(r.x(0), 0, r.z(0))) || !level.isLoaded(new BlockPos(r.x(r.size() - 1), 0, r.z(r.size() - 1)))) {
            return; // both ends must be in loaded chunks to set their signposts
        }
        List<BlockPos> points = new ArrayList<>(r.size());
        for (int i = 0; i < r.size(); i++) {
            points.add(new BlockPos(r.x(i), level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, r.x(i), r.z(i)), r.z(i)));
        }
        Optional<BlockPos> signA = signpost(level, points.get(0), a.settlement.name);
        Optional<BlockPos> signB = signpost(level, points.get(points.size() - 1), b.settlement.name);
        if (signA.isEmpty() || signB.isEmpty()) return;
        network.chart(level, points, new RoadNetwork.End(a.settlement.name, signA.get()),
                new RoadNetwork.End(b.settlement.name, signB.get()));
        link.charted = true;
    }

    /** A standing sign beside the road's end point, with the town's name on it. */
    private static Optional<BlockPos> signpost(ServerLevel level, BlockPos end, String town) {
        for (BlockPos at : List.of(end.east(2), end.west(2), end.north(2), end.south(2))) {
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

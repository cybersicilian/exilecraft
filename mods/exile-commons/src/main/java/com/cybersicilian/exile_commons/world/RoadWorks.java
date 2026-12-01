package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.town.Route;
import com.cybersicilian.exile_commons.town.Transport;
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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Town roads in the world (Ian, 1 Dec 2026: Via Romana is the road system, towns build onto it and traders walk it).
 * Every link gets a {@link Route}; as {@link Transport} lays a road, this paves the route three blocks wide in the
 * chunks that are loaded (gaps fill when their chunks next load); a finished road is charted on the {@link #network}
 * with a signpost at each town; and a road a player charted between two towns makes their link a road at once.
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
        if (link.route == null) {
            link.route = Route.straight(a.center.getX(), a.center.getZ(), b.center.getX(), b.center.getZ());
        }
        if (!link.charted && link.built.ordinal() <= Transport.Kind.ROAD.ordinal()) {
            network.chartedBetween(level, a.center, b.center, REACH).ifPresent(r -> Transport.charted(link, r));
        }
        int paved = pave(level, link, budget);
        if (!link.charted && link.built == Transport.Kind.ROAD && link.paved.cardinality() >= link.route.size()) {
            chart(level, link, a, b);
        }
        return paved;
    }

    /** Index past the last route point the road should reach today: all of it once built, else as far as laid. */
    static int target(Transport.Link link) {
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

    /** Three blocks wide from one route point to the next, on the ground, over soil, sand and gravel only. */
    private static void paveSegment(ServerLevel level, int ax, int az, int bx, int bz) {
        BlockState road = surface();
        int steps = Math.max(1, Math.max(Math.abs(bx - ax), Math.abs(bz - az)));
        boolean alongX = Math.abs(bx - ax) >= Math.abs(bz - az);
        for (int s = 0; s <= steps; s++) {
            int x = ax + Math.round((float) (bx - ax) * s / steps), z = az + Math.round((float) (bz - az) * s / steps);
            for (int w = -1; w <= 1; w++) {
                int px = alongX ? x : x + w, pz = alongX ? z + w : z;
                BlockPos ground = new BlockPos(px, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, px, pz) - 1, pz);
                if (!paveable(level.getBlockState(ground))) continue;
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

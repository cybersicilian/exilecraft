package com.cybersicilian.exile_commons.compat;

import com.cybersicilian.exile_commons.town.Route;
import com.cybersicilian.exile_commons.world.RoadNetwork;
import com.cybersicilian.exile_commons.world.RoadWorks;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.rasanovum.viaromana.path.Node;
import net.rasanovum.viaromana.path.PathGraph;
import net.rasanovum.viaromana.storage.path.PathDataManager;

/**
 * Via Romana as the pack's road network (Ian, 1 Dec 2026). Only this class names Via Romana's classes, and only when
 * it is loaded ({@code ModList.isLoaded("via_romana")} in ExileCommons). Towns' finished roads become charted
 * public roads with a signpost destination at each town, so players fast-travel between towns along them; a road a
 * player charts between two towns is found here and becomes that link's road ({@link RoadWorks}).
 */
public final class ViaRomanaRoads implements RoadNetwork {
    /** Most nodes searched between two towns (a charted network can be large). */
    private static final int SEARCH_LIMIT = 20_000;
    private static final float QUALITY = 1.0f;
    private static final float CLEARANCE = 3.0f;
    /** How far from ground a charted node may be found when asking whether the ground is road. */
    private static final int NODE_REACH = 24;
    /** Half a road's width: worn ground this near a charted segment is on the road. */
    private static final double HALF_WIDTH = 2.5;

    private ViaRomanaRoads() {
    }

    public static void init() {
        RoadWorks.network = new ViaRomanaRoads();
    }

    @Override
    public Optional<Route> chartedBetween(ServerLevel level, BlockPos a, BlockPos b, int reach) {
        PathGraph graph = PathGraph.getInstance(level);
        Optional<Node> start = graph.getNearestNode(a, reach), goal = graph.getNearestNode(b, reach);
        if (start.isEmpty() || goal.isEmpty() || start.get() == goal.get()) return Optional.empty();
        // Breadth-first along the charted connections: fewest nodes, which with even node spacing is near shortest.
        Map<Long, Long> came = new HashMap<>();
        ArrayDeque<Long> queue = new ArrayDeque<>();
        long from = start.get().getPos(), to = goal.get().getPos();
        came.put(from, from);
        queue.add(from);
        while (!queue.isEmpty() && came.size() < SEARCH_LIMIT) {
            long at = queue.poll();
            if (at == to) break;
            Optional<Node> node = graph.getNodeAt(BlockPos.of(at));
            if (node.isEmpty()) continue;
            for (long next : node.get().getConnectedNodes()) {
                if (came.putIfAbsent(next, at) == null) queue.add(next);
            }
        }
        if (!came.containsKey(to)) return Optional.empty();
        List<int[]> points = new ArrayList<>();
        for (long at = to; ; at = came.get(at)) {
            BlockPos p = BlockPos.of(at);
            points.add(new int[] {p.getX(), p.getZ()});
            if (at == from) break;
        }
        Collections.reverse(points);
        return points.size() < 2 ? Optional.empty() : Optional.of(Route.of(points));
    }

    @Override
    public void chart(ServerLevel level, List<BlockPos> points, End from, End to) {
        PathGraph graph = PathGraph.getInstance(level);
        List<Node.NodeData> nodes = new ArrayList<>(points.size());
        for (BlockPos p : points) nodes.add(new Node.NodeData(p, QUALITY, CLEARANCE));
        graph.createConnectedPath(nodes);
        destination(graph, points.get(0), from);
        destination(graph, points.get(points.size() - 1), to);
        PathDataManager.markDirty(level);
    }

    @Override
    public boolean charted(ServerLevel level, BlockPos pos) {
        PathGraph graph = PathGraph.getInstance(level);
        Optional<Node> near = graph.getNearestNode(pos, NODE_REACH);
        if (near.isEmpty()) return false;
        BlockPos a = BlockPos.of(near.get().getPos());
        if (flatDistanceSq(pos, a, a) <= HALF_WIDTH * HALF_WIDTH) return true;
        for (long next : near.get().getConnectedNodes()) {
            if (flatDistanceSq(pos, a, BlockPos.of(next)) <= HALF_WIDTH * HALF_WIDTH) return true;
        }
        return false;
    }

    /** Squared horizontal distance from p to the segment a-b. */
    private static double flatDistanceSq(BlockPos p, BlockPos a, BlockPos b) {
        double ax = a.getX() + 0.5, az = a.getZ() + 0.5, dx = b.getX() - a.getX(), dz = b.getZ() - a.getZ();
        double px = p.getX() + 0.5 - ax, pz = p.getZ() + 0.5 - az, len = dx * dx + dz * dz;
        double t = len == 0 ? 0 : Math.max(0, Math.min(1, (px * dx + pz * dz) / len));
        double ex = px - t * dx, ez = pz - t * dz;
        return ex * ex + ez * ez;
    }

    private static void destination(PathGraph graph, BlockPos nodePos, End end) {
        graph.getNodeAt(nodePos).ifPresent(node -> {
            node.setDestinationName(end.name());
            node.setDestinationIcon(Node.Icon.HOUSE);
        });
        graph.linkSignToNode(nodePos, end.signpost(), Node.LinkType.DESTINATION, null);
    }
}

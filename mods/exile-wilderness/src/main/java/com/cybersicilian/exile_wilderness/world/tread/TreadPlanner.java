package com.cybersicilian.exile_wilderness.world.tread;

import com.cybersicilian.exile_wilderness.world.sea.Fathom;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** Incremental, loaded-chunk-only planning between discovered waystations. */
public final class TreadPlanner {
    private static final int APPROACH = 16, VERTICAL = 64, MARGIN = 20, BUDGET = 30000;
    private static final int PER_TICK = 100, RETRY = 200, MAX_DISTANCE = 512;
    private static final Map<ServerLevel, Job> JOBS = new WeakHashMap<>();
    private static final Map<ServerLevel, Map<String, Long>> RETRIES = new WeakHashMap<>();
    private TreadPlanner() {}

    public static void onServerStopped() { JOBS.clear(); RETRIES.clear(); }

    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !level.dimension().equals(Fathom.LEVEL)) return;
        if (level.players().isEmpty()) { JOBS.remove(level); RETRIES.remove(level); return; }
        Job job = JOBS.get(level);
        if (job != null) {
            Optional<FloorRoute.Result> done = job.search.step(PER_TICK);
            if (done.isPresent()) {
                JOBS.remove(level);
                if (done.get().status() != FloorRoute.Status.FOUND || !publish(level, job, done.get().points()))
                    defer(level, job.a, job.b);
            }
            return;
        }
        if (level.getGameTime() % RETRY != 0) return;
        TreadRoutes ledger = TreadRoutes.get(level);
        List<BlockPos> stations = ledger.stations().keySet().stream().map(BlockPos::of)
                .sorted(Comparator.comparingDouble(p -> level.players().stream().mapToDouble(player -> {
                    double dx = player.getX() - p.getX(), dz = player.getZ() - p.getZ();
                    return dx * dx + dz * dz;
                }).min().orElse(Double.MAX_VALUE))).limit(64).toList();
        Map<String, Long> retries = RETRIES.computeIfAbsent(level, ignored -> new HashMap<>());
        retries.values().removeIf(until -> until <= level.getGameTime());
        List<Pair> edges = new ArrayList<>();
        for (int i = 0; i < stations.size(); i++) for (int j = i + 1; j < stations.size(); j++) {
            BlockPos a = stations.get(i), b = stations.get(j);
            double dx = a.getX() - b.getX(), dz = a.getZ() - b.getZ();
            double distance = dx * dx + dz * dz;
            if (distance <= MAX_DISTANCE * MAX_DISTANCE
                    && (!retries.containsKey(TreadRoutes.key(a, b)) || ledger.route(a, b).isPresent()))
                edges.add(new Pair(a, b, distance));
        }
        edges.sort(Comparator.comparingDouble(Pair::distance).thenComparing(p -> TreadRoutes.key(p.a, p.b)));
        int[] groups = new int[stations.size()];
        for (int i = 0; i < groups.length; i++) groups[i] = i;
        // Existing roads remain links even if a later station would change a minimum spanning tree.
        for (Pair edge : edges) if (ledger.route(edge.a, edge.b).isPresent())
            join(groups, stations.indexOf(edge.a), stations.indexOf(edge.b));
        List<Pair> candidates = new ArrayList<>();
        for (Pair edge : edges) {
            if (!join(groups, stations.indexOf(edge.a), stations.indexOf(edge.b))) continue;
            double mx = (edge.a.getX() + edge.b.getX()) / 2.0, mz = (edge.a.getZ() + edge.b.getZ()) / 2.0;
            boolean near = level.players().stream().anyMatch(p -> !p.isSpectator()
                    && p.position().distanceToSqr(new Vec3(mx, p.getY(), mz)) < MAX_DISTANCE * MAX_DISTANCE);
            if (near) candidates.add(edge);
        }
        if (candidates.isEmpty()) return;
        // Rotate failed or unavailable pairs so one blocked pair cannot starve the rest.
        Pair pair = candidates.get((int) Math.floorMod(level.getGameTime() / RETRY, candidates.size()));
        Optional<Job> started = begin(level, pair.a, pair.b);
        if (started.isPresent()) JOBS.put(level, started.get());
        else defer(level, pair.a, pair.b);
    }

    private static void defer(ServerLevel level, BlockPos a, BlockPos b) {
        RETRIES.computeIfAbsent(level, ignored -> new HashMap<>())
                .put(TreadRoutes.key(a, b), level.getGameTime() + 1200);
    }

    private static boolean join(int[] groups, int a, int b) {
        while (groups[a] != a) a = groups[a];
        while (groups[b] != b) b = groups[b];
        if (a == b) return false;
        groups[b] = a;
        return true;
    }

    private record Pair(BlockPos a, BlockPos b, double distance) {}
    private record Job(BlockPos a, BlockPos b, TreadFloor floor, FloorRoute.Search search) {}
    private record Approach(FloorRoute.Status status, FloorRoute.Point point) {}

    private static Optional<Job> begin(ServerLevel level, BlockPos a, BlockPos b) {
        int minX = Math.min(a.getX(), b.getX()) - APPROACH - MARGIN;
        int maxX = Math.max(a.getX(), b.getX()) + APPROACH + MARGIN;
        int minZ = Math.min(a.getZ(), b.getZ()) - APPROACH - MARGIN;
        int maxZ = Math.max(a.getZ(), b.getZ()) + APPROACH + MARGIN;
        TreadFloor floor = new TreadFloor(level, minX, maxX, minZ, maxZ);
        Approach first = approach(level, floor, a, b), last = approach(level, floor, b, a);
        if (first.status != FloorRoute.Status.FOUND || last.status != FloorRoute.Status.FOUND) return Optional.empty();
        return Optional.of(new Job(a, b, floor, new FloorRoute.Search(first.point, last.point, BUDGET, floor)));
    }

    private static Approach approach(ServerLevel level, TreadFloor floor, BlockPos from, BlockPos to) {
        int dx = to.getX() - from.getX(), dz = to.getZ() - from.getZ();
        int x = from.getX() + (Math.abs(dx) >= Math.abs(dz) ? Integer.signum(dx) * APPROACH : 0);
        int z = from.getZ() + (Math.abs(dx) < Math.abs(dz) ? Integer.signum(dz) * APPROACH : 0);
        if (!level.hasChunk(x >> 4, z >> 4)) return new Approach(FloorRoute.Status.PENDING, null);
        for (int offset = 0; offset <= VERTICAL * 2; offset++) {
            int dy = offset == 0 ? 0 : (offset + 1) / 2 * (offset % 2 == 1 ? 1 : -1);
            FloorRoute.Point p = new FloorRoute.Point(x, from.getY() + dy, z);
            FloorRoute.Cell cell = floor.check(p, p);
            if (cell == FloorRoute.Cell.PENDING) return new Approach(FloorRoute.Status.PENDING, null);
            if (cell == FloorRoute.Cell.OPEN) return new Approach(FloorRoute.Status.FOUND, p);
        }
        return new Approach(FloorRoute.Status.BLOCKED, null);
    }

    /** Chunks and obstacles can change while searching: check every edge again immediately before recording. */
    private static boolean publish(ServerLevel level, Job job, List<FloorRoute.Point> path) {
        if (path.size() < 2) return false;
        List<BlockPos> points = new ArrayList<>(path.size());
        FloorRoute.Point previous = path.get(0);
        for (FloorRoute.Point p : path) {
            if (job.floor.check(previous, p) != FloorRoute.Cell.OPEN) return false;
            points.add(new BlockPos(p.x(), p.y(), p.z()));
            previous = p;
        }
        return TreadRoutes.get(level).putBetween(job.a, job.b, points);
    }
}

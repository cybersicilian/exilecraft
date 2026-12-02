package com.cybersicilian.exile_wilderness.geo;

import com.cybersicilian.exile.rules.realm.world.Feature;
import com.cybersicilian.exile.rules.realm.world.Feature.Kind;
import com.cybersicilian.exile_wilderness.geo.RegionOutline.Point;
import com.cybersicilian.exile_wilderness.geo.Terrain.Ground;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import java.util.Set;
import java.util.TreeMap;

/**
 * One region's own features, read off the world plan over its lattice points (RegionOutline); RegionFeatures adds the
 * ones its borders make (passes, fords between regions). Each comes from something the plan already holds:
 * <ul>
 *   <li><b>Peak</b>: the region's named highest point (Region.peak, #485).</li>
 *   <li><b>River</b>: each of the drainage plan's rivers with a vertex in the region (PlannedRivers), and each river the
 *   biomes draw (Ground.RIVER, traced and named by the place index), at its point nearest the region's middle, named.</li>
 *   <li><b>Ford</b>: on each river, its narrowest point in the region (the nearest the middle among those near as
 *   narrow), when no wider than fordWidth: the plan's channel width, or the river ground's width across.</li>
 *   <li><b>Confluence</b>: where one of the plan's rivers runs into another inside the region.</li>
 *   <li><b>Floodplain</b>: land within floodReach of a river and no more than floodRise above its water, when there are
 *   plainPoints of it.</li>
 *   <li><b>Coast</b>: beach ground, or land with open sea on the next lattice point; named for the region when it is a
 *   coast. <b>Harbour</b>: the coast point whose water is most sheltered (Shelter), when sheltered enough.</li>
 *   <li><b>Marsh</b>: the heart of its marsh ground, when there are marshPoints of it; named for the region when it is a
 *   marsh.</li>
 * </ul>
 * A feature's point is in the region; its extent is the ground it covers (a river's course, a coast's shore points), so
 * a site can be found on a river far from the river's point. Heights come from the plan's surface (SurfaceHeights), so
 * a reading adds no terrain height reads. Pure, and the same on every run: every list is read in a fixed order.
 */
final class FeatureReader {
    /** A feature, the ground it covers (its own point for a point feature), and the river it marks (a WaterBody id). */
    record Found(Feature feature, List<Point> extent, OptionalLong river) {
        Found {
            extent = List.copyOf(extent);
        }

        static Found at(Kind kind, String name, Point p, OptionalLong river) {
            return new Found(new Feature(kind, name, "", p.x(), p.z()), List.of(p), river);
        }
    }

    /** Water a floodplain is read against: a point of a river and its water top. */
    private record Water(Point at, int level) {
    }

    /** Steps between a harbour's ray probes, in blocks of ground. */
    private static final int RAY_STEP = 8;
    /** Rivers' crossings within this share of the narrowest count as as narrow (so the ford can sit nearer the middle). */
    private static final double AS_NARROW = 1.1;

    private final Geography geo;
    private final Terrain terrain;
    private final Ball ball;
    private final SurfaceHeights heights;
    private final PlannedRivers rivers;
    private final FeatureTuning tuning;
    private final Set<Long> plannedIds = new HashSet<>();

    FeatureReader(Geography geo, Ball ball, SurfaceHeights heights, PlannedRivers rivers, FeatureTuning tuning) {
        this.geo = geo;
        this.terrain = geo.terrain();
        this.ball = ball;
        this.heights = heights;
        this.rivers = rivers;
        this.tuning = tuning;
        rivers.rivers().forEach(r -> plannedIds.add(r.body().id()));
    }

    List<Found> read(RegionOutline outline) {
        Region region = geo.region(outline.key());
        List<Found> out = new ArrayList<>();
        if (region.peak() != null) {
            Region.Peak p = region.peak();
            out.add(Found.at(Kind.PEAK, p.name(), new Point(p.x(), p.z()), OptionalLong.empty()));
        }
        if (outline.points().isEmpty()) {
            return out;
        }
        Map<Long, Ground> grounds = new HashMap<>();
        double[] middle = ball.point(region.x(), region.z());
        List<Water> water = new ArrayList<>();
        plannedRivers(outline, middle, out, water);
        groundRivers(outline, middle, grounds, out, water);
        confluences(outline, out);
        floodplain(outline, grounds, water, out);
        coast(outline, region, middle, grounds, out);
        marsh(outline, region, grounds, out);
        return out;
    }

    private void plannedRivers(RegionOutline outline, double[] middle, List<Found> out, List<Water> water) {
        int[] box = box(outline);
        for (int r : rivers.near(box[0], box[1], box[2], box[3])) {
            PlannedRivers.River river = rivers.rivers().get(r);
            List<PlannedRivers.Vertex> inside = new ArrayList<>();
            for (PlannedRivers.Vertex v : river.vertices()) {
                if (in(outline, v.x(), v.z())) {
                    inside.add(v);
                }
            }
            if (inside.isEmpty()) {
                continue;
            }
            List<Point> course = inside.stream().map(v -> new Point(v.x(), v.z())).toList();
            OptionalLong id = OptionalLong.of(river.body().id());
            out.add(new Found(feature(Kind.RIVER, river.body().name(), nearest(course, middle)), course, id));
            double narrowest = inside.stream().mapToDouble(PlannedRivers.Vertex::width).min().orElseThrow();
            if (narrowest <= tuning.fordWidth()) {
                List<Point> narrow = inside.stream().filter(v -> v.width() <= narrowest * AS_NARROW)
                        .map(v -> new Point(v.x(), v.z())).toList();
                out.add(Found.at(Kind.FORD, "", nearest(narrow, middle), id));
            }
            inside.forEach(v -> water.add(new Water(new Point(v.x(), v.z()), v.level())));
        }
    }

    /** Rivers the biomes draw that the plan doesn't (WaterIndex traces and names them), by body id. */
    private void groundRivers(RegionOutline outline, double[] middle, Map<Long, Ground> grounds, List<Found> out,
                              List<Water> water) {
        Map<Long, List<Point>> byBody = new TreeMap<>();
        Map<Long, WaterBody> bodies = new HashMap<>();
        for (Point p : outline.points()) {
            if (ground(grounds, p.x(), p.z()) != Ground.RIVER) {
                continue;
            }
            WaterBody b = geo.waterAt(p.x(), p.z());
            if (b != null && b.kind() == WaterBody.Kind.RIVER && !plannedIds.contains(b.id())) {
                byBody.computeIfAbsent(b.id(), k -> new ArrayList<>()).add(p);
                bodies.put(b.id(), b);
            }
        }
        int sea = terrain.seaLevel() - 1;
        byBody.forEach((id, points) -> {
            OptionalLong river = OptionalLong.of(id);
            out.add(new Found(feature(Kind.RIVER, bodies.get(id).name(), nearest(points, middle)), points, river));
            List<RiverGround.Run> runs = new ArrayList<>();
            for (Point p : points) {
                RiverGround.across(terrain, p.x(), p.z(), outline.pitch(), tuning.scan()).ifPresent(runs::add);
                water.add(new Water(p, Math.max(sea, heights.at(p.x(), p.z()))));
            }
            double narrowest = runs.stream().mapToDouble(RiverGround.Run::width).min().orElse(Double.MAX_VALUE);
            if (narrowest <= tuning.fordWidth()) {
                List<Point> narrow = runs.stream().filter(r -> r.width() <= narrowest * AS_NARROW)
                        .map(r -> new Point(r.x(), r.z())).toList();
                out.add(Found.at(Kind.FORD, "", nearest(narrow, middle), river));
            }
        });
    }

    private void confluences(RegionOutline outline, List<Found> out) {
        for (PlannedRivers.Join j : rivers.joins()) {
            if (in(outline, j.x(), j.z())) {
                long main = rivers.rivers().get(j.main()).body().id();
                out.add(Found.at(Kind.CONFLUENCE, "", new Point(j.x(), j.z()), OptionalLong.of(main)));
            }
        }
    }

    private void floodplain(RegionOutline outline, Map<Long, Ground> grounds, List<Water> water, List<Found> out) {
        if (water.isEmpty()) {
            return;
        }
        double reach = ball.chord2For(tuning.floodReach());
        List<double[]> at = water.stream().map(w -> ball.point(w.at().x(), w.at().z())).toList();
        List<Point> plain = new ArrayList<>();
        for (Point p : outline.points()) {
            if (ground(grounds, p.x(), p.z()).water()) {
                continue;
            }
            double[] q = ball.point(p.x(), p.z());
            int level = Integer.MIN_VALUE;
            double best = reach;
            for (int i = 0; i < at.size(); i++) {
                double d = chord2(q, at.get(i));
                if (d <= best) {
                    best = d;
                    level = water.get(i).level();
                }
            }
            if (level != Integer.MIN_VALUE && heights.at(p.x(), p.z()) - level <= tuning.floodRise()) {
                plain.add(p);
            }
        }
        if (plain.size() >= tuning.plainPoints()) {
            out.add(new Found(feature(Kind.FLOODPLAIN, "", nearest(plain, centre(plain))), plain, OptionalLong.empty()));
        }
    }

    private void coast(RegionOutline outline, Region region, double[] middle, Map<Long, Ground> grounds, List<Found> out) {
        int pitch = outline.pitch();
        List<Point> shore = new ArrayList<>();
        Point harbour = null;
        int sheltered = tuning.shelterHits() - 1;
        for (Point p : outline.points()) {
            Ground g = ground(grounds, p.x(), p.z());
            if (g.water()) {
                continue;
            }
            Point sea = null;
            for (int[] d : new int[][] {{pitch, 0}, {-pitch, 0}, {0, pitch}, {0, -pitch}}) {
                if (sea == null && ground(grounds, p.x() + d[0], p.z() + d[1]) == Ground.OCEAN) {
                    sea = new Point(p.x() + d[0], p.z() + d[1]);
                }
            }
            if (g == Ground.SHORE || sea != null) {
                shore.add(p);
            }
            if (sea != null) {
                int hits = Shelter.hits(terrain, ball, sea.x(), sea.z(), tuning.shelterReach(), RAY_STEP);
                if (hits > sheltered || hits == sheltered && harbour != null
                        && chord2(ball.point(p.x(), p.z()), middle) < chord2(ball.point(harbour.x(), harbour.z()), middle)) {
                    harbour = p;
                    sheltered = hits;
                }
            }
        }
        if (shore.isEmpty()) {
            return;
        }
        String name = region.kind() == RegionKind.COAST ? region.name() : "";
        out.add(new Found(feature(Kind.COAST, name, nearest(shore, middle)), shore, OptionalLong.empty()));
        if (harbour != null) {
            out.add(Found.at(Kind.HARBOUR, "", harbour, OptionalLong.empty()));
        }
    }

    private void marsh(RegionOutline outline, Region region, Map<Long, Ground> grounds, List<Found> out) {
        List<Point> marsh = outline.points().stream()
                .filter(p -> ground(grounds, p.x(), p.z()) == Ground.MARSH).toList();
        if (marsh.size() >= tuning.marshPoints()) {
            String name = region.kind() == RegionKind.MARSH ? region.name() : "";
            out.add(new Found(feature(Kind.MARSH, name, nearest(marsh, centre(marsh))), marsh, OptionalLong.empty()));
        }
    }

    private boolean in(RegionOutline outline, int x, int z) {
        return geo.regions().keyAt(x, z).equals(outline.key());
    }

    private Ground ground(Map<Long, Ground> grounds, int x, int z) {
        return grounds.computeIfAbsent(Seeded.pack(x, z), k -> terrain.ground(x, z));
    }

    /** The outline's map box, a lattice step wider all round: {minX, minZ, maxX, maxZ}. */
    private static int[] box(RegionOutline outline) {
        int[] b = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
        for (Point p : outline.points()) {
            b[0] = Math.min(b[0], p.x() - outline.pitch());
            b[1] = Math.min(b[1], p.z() - outline.pitch());
            b[2] = Math.max(b[2], p.x() + outline.pitch());
            b[3] = Math.max(b[3], p.z() + outline.pitch());
        }
        return b;
    }

    private static Feature feature(Kind kind, String name, Point at) {
        return new Feature(kind, name, "", at.x(), at.z());
    }

    /** The point nearest a point on the ball (by chord, so by great circle too); the first such on a tie. */
    private Point nearest(List<Point> points, double[] to) {
        Point best = points.get(0);
        double bestD = Double.MAX_VALUE;
        for (Point p : points) {
            double d = chord2(ball.point(p.x(), p.z()), to);
            if (d < bestD) {
                best = p;
                bestD = d;
            }
        }
        return best;
    }

    /** The mean of the points as points on the ball: the middle of a patch, for its heart to be the point nearest it. */
    private double[] centre(List<Point> points) {
        double[] m = new double[3];
        for (Point p : points) {
            double[] q = ball.point(p.x(), p.z());
            for (int a = 0; a < 3; a++) {
                m[a] += q[a] / points.size();
            }
        }
        return m;
    }

    private static double chord2(double[] a, double[] b) {
        double dx = a[0] - b[0];
        double dy = a[1] - b[1];
        double dz = a[2] - b[2];
        return dx * dx + dy * dy + dz * dz;
    }
}

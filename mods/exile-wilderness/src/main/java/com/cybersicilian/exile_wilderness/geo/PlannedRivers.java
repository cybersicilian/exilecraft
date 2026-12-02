package com.cybersicilian.exile_wilderness.geo;

import com.cybersicilian.exile_wilderness.geo.drainage.Channel;
import com.cybersicilian.exile_wilderness.geo.drainage.DrainageGrid;
import com.cybersicilian.exile_wilderness.geo.drainage.DrainagePlan;
import com.cybersicilian.exile_wilderness.geo.drainage.Watercourses;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;

/**
 * The drainage plan's rivers (its courses of kind RIVER, geo/drainage/Watercourses) as lines the feature reader can
 * measure: each a run of vertices from source to mouth at its cells' nodes (Channel), with the channel's width and water
 * top there, and the places where one river runs into another (confluences). Streams are left out: they are crossed
 * anywhere, and the history reads rivers. Indexed by tile, so a region looks only at the rivers near it.
 *
 * <p>A width is the channel as the plan draws it, in the world's own blocks: what a ford or a bridge spans. The node line
 * runs within a few blocks of the drawn channel (its bow is a sixth of a cell), close enough to say where a river is.
 * Pure: built once from the plan, read by any thread.
 */
final class PlannedRivers {
    private static final int TILE = 256;
    static final PlannedRivers NONE = new PlannedRivers(List.of(), List.of());

    /** A point along a river: where, the channel's width bank to bank, and its water top. */
    record Vertex(int x, int z, double width, int level) {
    }

    /** One river: its plan body (named as the place index names it) and its vertices from source to mouth. */
    record River(Watercourses.Ref ref, WaterBody body, List<Vertex> vertices) {
    }

    /** Where a tributary river runs into a bigger one (both indices into rivers()), at the node of the cell they meet in. */
    record Join(int x, int z, int tributary, int main) {
    }

    /** Where a line crosses a river: the river's index, the point, and the channel's width there. */
    record Cut(int river, int x, int z, double width) {
    }

    /** A stretch of a river between two vertices: the river's index and its first vertex's. */
    private record Reach(int river, int from) {
    }

    private final List<River> rivers;
    private final List<Join> joins;
    private final Map<Long, List<Reach>> tiles = new HashMap<>();

    private PlannedRivers(List<River> rivers, List<Join> joins) {
        this.rivers = List.copyOf(rivers);
        this.joins = List.copyOf(joins);
        for (int r = 0; r < this.rivers.size(); r++) {
            List<Vertex> v = this.rivers.get(r).vertices();
            for (int k = 0; k + 1 < v.size(); k++) {
                Vertex a = v.get(k);
                Vertex b = v.get(k + 1);
                for (int tx = tile(Math.min(a.x(), b.x())); tx <= tile(Math.max(a.x(), b.x())); tx++) {
                    for (int tz = tile(Math.min(a.z(), b.z())); tz <= tile(Math.max(a.z(), b.z())); tz++) {
                        tiles.computeIfAbsent(Seeded.pack(tx, tz), t -> new ArrayList<>()).add(new Reach(r, k));
                    }
                }
            }
        }
    }

    /** The rivers of the geography's plan, named as its place index names them; none while there is no plan. */
    static PlannedRivers of(Geography geo) {
        return geo.watercourses().map(w -> build(w, ref -> geo.planned(w, ref))).orElse(NONE);
    }

    private static PlannedRivers build(Watercourses w, Function<Watercourses.Ref, WaterBody> names) {
        Channel ch = w.channel();
        DrainagePlan plan = ch.plan();
        DrainageGrid g = plan.grid();
        Set<Integer> ids = new TreeSet<>();
        for (int k = 0; k < g.cells(); k++) {
            Watercourses.Ref r = plan.wet(k) ? w.of(k) : null;
            if (r != null && r.kind() == WaterBody.Kind.RIVER) {
                ids.add(r.id());
            }
        }
        List<River> rivers = new ArrayList<>();
        Map<Integer, Integer> index = new HashMap<>();
        for (int id : ids) {
            int[] cells = w.cells(id); // from its end up to its source
            List<Vertex> vs = new ArrayList<>();
            for (int k = cells.length - 1; k >= 0; k--) {
                vs.add(vertex(ch, cells[k], cells[k], plan.level(cells[k])));
            }
            int p = plan.parent(id);
            if (p >= 0) { // on to where it ends: the sea, a lake, or the river it joins
                vs.add(vertex(ch, p, id, plan.wet(p) ? plan.level(p) : g.seaLevel() - 1));
            }
            Watercourses.Ref ref = new Watercourses.Ref(WaterBody.Kind.RIVER, id);
            index.put(id, rivers.size());
            rivers.add(new River(ref, names.apply(ref), List.copyOf(vs)));
        }
        List<Join> joins = new ArrayList<>();
        for (int r = 0; r < rivers.size(); r++) {
            int end = rivers.get(r).ref().id();
            int p = plan.parent(end);
            Watercourses.Ref main = p < 0 || plan.sea(p) ? null : w.of(p);
            if (main != null && main.kind() == WaterBody.Kind.RIVER && main.id() != end && index.containsKey(main.id())) {
                double[] at = ch.node(p);
                joins.add(new Join((int) Math.floor(at[0]), (int) Math.floor(at[1]), r, index.get(main.id())));
            }
        }
        return new PlannedRivers(rivers, joins);
    }

    /** A vertex at a cell's node, as wide as the channel the plan draws for another cell's catchment. */
    private static Vertex vertex(Channel ch, int at, int widthOf, int level) {
        double[] n = ch.node(at);
        double width = 2 * ch.plan().config().halfWidth(ch.plan().catchment(widthOf));
        return new Vertex((int) Math.floor(n[0]), (int) Math.floor(n[1]), width, level);
    }

    List<River> rivers() {
        return rivers;
    }

    List<Join> joins() {
        return joins;
    }

    /** Every river with a vertex or a stretch in the box, by index. */
    Set<Integer> near(double minX, double minZ, double maxX, double maxZ) {
        Set<Integer> out = new TreeSet<>();
        for (Reach r : reaches(minX, minZ, maxX, maxZ)) {
            out.add(r.river());
        }
        return out;
    }

    /** The widest river the line from a to b crosses, and where; empty when it crosses none. */
    Optional<Cut> widest(double ax, double az, double bx, double bz) {
        Cut best = null;
        for (Reach r : reaches(Math.min(ax, bx), Math.min(az, bz), Math.max(ax, bx), Math.max(az, bz))) {
            Vertex c = rivers.get(r.river()).vertices().get(r.from());
            Vertex d = rivers.get(r.river()).vertices().get(r.from() + 1);
            double[] hit = intersect(ax, az, bx, bz, c.x(), c.z(), d.x(), d.z());
            if (hit == null) {
                continue;
            }
            double width = Math.max(c.width(), d.width());
            if (best == null || width > best.width()) {
                best = new Cut(r.river(), (int) Math.floor(hit[0]), (int) Math.floor(hit[1]), width);
            }
        }
        return Optional.ofNullable(best);
    }

    /** The stretches with an end in a tile the box overlaps, in tile order and once each. */
    private Set<Reach> reaches(double minX, double minZ, double maxX, double maxZ) {
        Set<Reach> out = new LinkedHashSet<>();
        for (int tx = tile(minX); tx <= tile(maxX); tx++) {
            for (int tz = tile(minZ); tz <= tile(maxZ); tz++) {
                out.addAll(tiles.getOrDefault(Seeded.pack(tx, tz), List.of()));
            }
        }
        return out;
    }

    private static int tile(double blocks) {
        return (int) Math.floor(blocks / TILE);
    }

    /** Where segment a-b meets segment c-d, or null when they don't. */
    static double[] intersect(double ax, double az, double bx, double bz, double cx, double cz, double dx, double dz) {
        double rx = bx - ax;
        double rz = bz - az;
        double sx = dx - cx;
        double sz = dz - cz;
        double den = rx * sz - rz * sx;
        if (Math.abs(den) < 1e-9) {
            return null; // parallel: a river along the line is not a crossing of it
        }
        double t = ((cx - ax) * sz - (cz - az) * sx) / den;
        double u = ((cx - ax) * rz - (cz - az) * rx) / den;
        if (t < 0 || t > 1 || u < 0 || u > 1) {
            return null;
        }
        return new double[] {ax + t * rx, az + t * rz};
    }
}

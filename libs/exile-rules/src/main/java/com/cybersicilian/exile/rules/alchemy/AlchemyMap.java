package com.cybersicilian.exile.rules.alchemy;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * One base's brew map (Alchemy tab, the map and "Bases open bigger maps"). Water is small; tincture is wider; oil
 * holds coatings only; the resonant base opens an outer ring of six far regions, one per fantasy element. Effect
 * nodes catch the marker within their radius; curdle patches (toxic and volatile excess) spoil a brew to sludge.
 *
 * @param base        the base's id (water, tincture, oil, resonant)
 * @param innerRadius radius of the inner map, which the fog rings divide in four
 * @param outerRadius how far the marker can go; equal to innerRadius unless the base has far regions
 */
public record AlchemyMap(String id, String base, double innerRadius, double outerRadius, List<Node> nodes,
                         List<Curdle> curdles, List<FarRegion> farRegions) {

    /**
     * An effect node.
     *
     * @param id          the effect it brews (also the Ledger key)
     * @param catchRadius base catch radius; landing accuracy is measured against it
     * @param element     the fantasy element whose reagent must be in the brew to heat it, or null
     * @param xp          Alchemy XP for steering a brew onto it
     */
    public record Node(String id, BrewKind kind, Vec2 pos, double catchRadius, String element, double xp) {
        public Node {
            if (catchRadius <= 0) throw new IllegalArgumentException(id + ": catch radius must be positive");
        }
    }

    /** A dark curdle patch. */
    public record Curdle(Vec2 centre, double radius) {
        public boolean contains(Vec2 p) { return p.distance(centre) < radius; }

        /**
         * The first point along a to b that enters the patch, as a share of the segment in [0, 1], or -1 if the
         * segment never enters it. A segment starting inside enters at 0.
         */
        public double firstHit(Vec2 a, Vec2 b) {
            if (contains(a)) return 0;
            Vec2 d = b.minus(a);
            Vec2 f = a.minus(centre);
            double qa = d.dot(d);
            if (qa == 0) return -1;
            double qb = 2 * f.dot(d);
            double qc = f.dot(f) - radius * radius;
            double disc = qb * qb - 4 * qa * qc;
            if (disc <= 0) return -1; // misses, or only grazes the rim
            double t = (-qb - Math.sqrt(disc)) / (2 * qa);
            return t >= 0 && t <= 1 ? t : -1;
        }
    }

    /** A far region of the outer ring: a sector between two bearings (clockwise from north, degrees). */
    public record FarRegion(String element, double fromBearing, double toBearing) {
        public boolean containsBearing(double b) {
            return fromBearing <= toBearing ? b >= fromBearing && b < toBearing : b >= fromBearing || b < toBearing;
        }
    }

    public AlchemyMap {
        nodes = List.copyOf(nodes);
        curdles = List.copyOf(curdles);
        farRegions = List.copyOf(farRegions);
        if (innerRadius <= 0 || outerRadius < innerRadius) throw new IllegalArgumentException(id + ": bad radii");
        Set<String> seen = new HashSet<>();
        for (Node n : nodes) if (!seen.add(n.id())) throw new IllegalArgumentException(id + ": duplicate node " + n.id());
    }

    public Optional<Node> node(String nodeId) {
        for (Node n : nodes) if (n.id().equals(nodeId)) return Optional.of(n);
        return Optional.empty();
    }

    public boolean inCurdle(Vec2 p) {
        for (Curdle c : curdles) if (c.contains(p)) return true;
        return false;
    }

    /** The earliest curdle entry along a to b, as a share of the segment, or -1. */
    public double firstCurdleHit(Vec2 a, Vec2 b) {
        double best = -1;
        for (Curdle c : curdles) {
            double t = c.firstHit(a, b);
            if (t >= 0 && (best < 0 || t < best)) best = t;
        }
        return best;
    }

    /** The far region a point sits in, if it is past the inner map. */
    public Optional<FarRegion> farRegionAt(Vec2 p) {
        if (p.length() <= innerRadius) return Optional.empty();
        double b = p.bearing();
        for (FarRegion r : farRegions) if (r.containsBearing(b)) return Optional.of(r);
        return Optional.empty();
    }

    /**
     * The same map cut down to {@code reach} for a smaller vessel (the clay cauldron): the marker stops at that
     * radius, only nodes inside it can be brewed, curdles reaching into it stay, and far regions go. The id is
     * unchanged, so a recipe card written in the small vessel repeats in the big one. A reach at or past the
     * outer radius returns this map.
     */
    public AlchemyMap within(double reach) {
        if (!(reach > 0) || reach >= outerRadius) return this;
        List<Node> keep = new ArrayList<>();
        for (Node n : nodes) if (n.pos().length() <= reach) keep.add(n);
        List<Curdle> near = new ArrayList<>();
        for (Curdle c : curdles) if (c.centre().length() - c.radius() < reach) near.add(c);
        double inner = Math.min(innerRadius, reach);
        return new AlchemyMap(id, base, inner, reach, keep, near, reach > innerRadius ? farRegions : List.of());
    }

    /** Nodes sorted nearest first from {@code p} (ties by id, so the order is always the same). */
    public List<Node> nodesByDistance(Vec2 p) {
        List<Node> out = new ArrayList<>(nodes);
        out.sort(Comparator.comparingDouble((Node n) -> n.pos().distance(p)).thenComparing(Node::id));
        return out;
    }
}

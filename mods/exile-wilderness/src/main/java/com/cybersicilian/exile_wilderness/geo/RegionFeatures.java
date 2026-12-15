package com.cybersicilian.exile_wilderness.geo;

import com.cybersicilian.exile.rules.realm.world.Feature;
import com.cybersicilian.exile.rules.realm.world.Feature.Kind;
import com.cybersicilian.exile_wilderness.geo.FeatureReader.Found;
import com.cybersicilian.exile_wilderness.geo.RegionCrossings.Crossing;
import com.cybersicilian.exile_wilderness.geo.RegionOutline.Point;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;

/**
 * What the realm history reads off the map (docs/lore-generation.md § What the geography gives the history): each
 * region's features, and how it meets each neighbour. Everything comes from the world plan Exile Wilderness already
 * works out from the seed before any chunk generates: the regions grown on the ball and their graph (RegionOutline),
 * named peaks and waters (#485), the drainage plan's rivers (#1578, PlannedRivers) and the terrain's ground and height.
 * A region's own features are FeatureReader's; its borders add a pass or a ford where it meets a neighbour that way
 * (RegionCrossings), listed in both regions, so a link can point at the feature it crosses at.
 *
 * <p>What the terrain's plan does not hold comes from the {@link SeedSource}s given (#1674): ore bodies and the
 * landforms read as cave mouths and volcanic ground from the ore plan ({@link OreBodies}), and in game the lava plan's
 * vents and other generators' structure starts, the Starfall's craters among them (world/places/SeedSources). Their
 * features follow the region's own and come before what its borders add. Not read: confluences of the rivers the
 * biomes draw (they are no graph; the drainage plan's joins are the confluences), and the caves the noise router and
 * the carvers cut, which have no plan.
 *
 * <p>Make one once the drainage plan stands (its rivers are read when this is made); then everything is a pure function
 * of the seed. Results are cached, so the history can ask freely. Off the main thread: the first read of a stretch of
 * country reads a lot of terrain. To read many regions at once, prepare them first on as many threads as you like
 * (prepare: all the terrain a reading reads, no names claimed), then ask for their features and links in a fixed order
 * on one thread: the rivers the biomes draw are named as they are first asked for (WaterIndex, NameBook: first come,
 * first served), so asking in the same order gives the same names, prepared or not.
 */
public final class RegionFeatures {
    /** Features that cover ground (found on anywhere along it), as against those at one point. */
    private static final Set<Kind> STRETCHES = EnumSet.of(Kind.RIVER, Kind.COAST, Kind.MARSH, Kind.FLOODPLAIN);

    /** An unordered pair of regions, kept in RegionOutline.ORDER. */
    private record Pair(Region.Key lo, Region.Key hi) {
        static Pair of(Region.Key a, Region.Key b) {
            return RegionOutline.ORDER.compare(a, b) <= 0 ? new Pair(a, b) : new Pair(b, a);
        }
    }

    /** A region read: its features (each with the ground it covers) and its links, whose features index into them. */
    private record Reading(List<Found> found, List<Feature> features, List<RegionLink> links) {
    }

    private final Geography geo;
    private final Ball ball;
    private final FeatureReader reader;
    private final RegionCrossings crossings;
    private final WaterAhead ahead;
    private final Memo<Region.Key, RegionOutline> outlines = new Memo<>();
    private final Memo<Region.Key, FeatureReader.Draft> drafts = new Memo<>();
    private final Memo<Pair, Optional<RegionCrossings.Draft>> crossed = new Memo<>();
    private final Memo<Pair, Optional<Crossing>> met = new Memo<>();
    private final Memo<Region.Key, Reading> readings = new Memo<>();
    private final Memo<Region.Key, List<Feature>> extras = new Memo<>();
    private final List<SeedSource> sources;

    public RegionFeatures(Geography geography) {
        this(geography, FeatureTuning.DEFAULT);
    }

    public RegionFeatures(Geography geography, FeatureTuning tuning) {
        this(geography, tuning, List.of());
    }

    /** With what else the world plan knows of a region at seed time: ore bodies, cave mouths, structure starts. */
    public RegionFeatures(Geography geography, List<SeedSource> sources) {
        this(geography, FeatureTuning.DEFAULT, sources);
    }

    public RegionFeatures(Geography geography, FeatureTuning tuning, List<SeedSource> sources) {
        this.sources = List.copyOf(sources);
        this.geo = geography;
        this.ball = Ball.of(geography.regions().cells());
        PlannedRivers rivers = PlannedRivers.of(geography);
        SurfaceHeights heights = SurfaceHeights.of(geography);
        this.reader = new FeatureReader(geography, ball, heights, rivers, tuning);
        this.crossings = new RegionCrossings(geography, ball, heights, rivers, tuning);
        this.ahead = geography.waterAhead();
    }

    /**
     * Works out ahead, on the calling thread, all of the region's reading that reads the terrain: its own features
     * short of the biomes' rivers' names, how it meets each neighbour, and the water lookups those will make. Safe on
     * many threads at once, and claims no name, so features and links answer afterwards as they would have without it.
     */
    public void prepare(Region.Key key) {
        reader.lakePoints(outline(key), ahead::warm);
        draft(key).waterPoints().forEach(p -> ahead.warm(p.x(), p.z()));
        extra(key);
        for (Region.Key other : outline(key).neighbours()) {
            crossingDraft(Pair.of(key, other)).filter(RegionCrossings.Draft::asksWater)
                    .ifPresent(c -> ahead.warm(c.x(), c.z()));
        }
    }

    /**
     * The region's features in a fixed order: its peak, rivers, fords, confluences, floodplain, coast and harbour, marsh
     * and lakes, then what the seed sources add (ore bodies, cave mouths, volcanic ground, structure starts), then what
     * its borders add, neighbour by neighbour: passes, fords, bridges, and a border river it holds no point of.
     * Positions are blocks on the map.
     */
    public List<Feature> features(Region.Key key) {
        return reading(key).features();
    }

    /** Every neighbour of the region and how it meets it, in RegionOutline.ORDER. */
    public List<RegionLink> links(Region.Key key) {
        return reading(key).links();
    }

    /** How from meets to, with the feature index in from's features; empty when they are not neighbours. */
    public Optional<RegionLink> link(Region.Key from, Region.Key to) {
        return links(from).stream().filter(l -> l.to().equals(to)).findFirst();
    }

    /** The region's ground on the lattice and its borders: the region graph at this region (Regions.outline). */
    public RegionOutline outline(Region.Key key) {
        return outlines.get(key, geo.regions()::outline);
    }

    /**
     * The feature a site at (x, z) in the region sits on (for building a Land's free sites, #1420): the one whose ground
     * lies within radius blocks of it on the ball, a river's or coast's anywhere along it. A point feature in reach (a
     * ford, a confluence, a harbour, a pass, a peak) wins over a stretch (a river, a coast, a marsh, a floodplain); then
     * the nearer, then the lower index. Empty for open ground.
     */
    public Optional<Integer> featureAt(Region.Key key, int x, int z, int radius) {
        return featureAt(key, x, z, radius, EnumSet.allOf(Kind.class));
    }

    /** As above, among the features of the given kinds only. */
    public Optional<Integer> featureAt(Region.Key key, int x, int z, int radius, Set<Kind> kinds) {
        List<Found> found = reading(key).found();
        List<List<Point>> extents = found.stream().map(Found::extent).toList();
        return pick(found.stream().map(Found::feature).toList(), extents, x, z, radius, kinds);
    }

    /** As above for any list of features (a Land's, say), by their points alone. */
    public Optional<Integer> featureAt(List<Feature> features, int x, int z, int radius) {
        List<List<Point>> extents = features.stream().map(f -> List.of(new Point(f.x(), f.z()))).toList();
        return pick(features, extents, x, z, radius, EnumSet.allOf(Kind.class));
    }

    private Optional<Integer> pick(List<Feature> features, List<List<Point>> extents, int x, int z, int radius,
                                   Set<Kind> kinds) {
        int best = -1;
        double bestD = Double.MAX_VALUE;
        boolean bestStretch = true;
        for (int i = 0; i < features.size(); i++) {
            Feature f = features.get(i);
            if (!kinds.contains(f.kind())) {
                continue;
            }
            double d = Double.MAX_VALUE;
            for (Point p : extents.get(i)) {
                d = Math.min(d, ball.dist(x, z, p.x(), p.z()));
            }
            boolean stretch = STRETCHES.contains(f.kind());
            if (d <= radius && (best < 0 || bestStretch && !stretch || bestStretch == stretch && d < bestD)) {
                best = i;
                bestD = d;
                bestStretch = stretch;
            }
        }
        return best < 0 ? Optional.empty() : Optional.of(best);
    }

    private Reading reading(Region.Key key) {
        return readings.get(key, this::read);
    }

    private FeatureReader.Draft draft(Region.Key key) {
        return drafts.get(key, k -> reader.draft(outline(k)));
    }

    /** What the seed sources hold of the region, each source's features in its own order. */
    private List<Feature> extra(Region.Key key) {
        return extras.get(key, k -> {
            List<Feature> out = new ArrayList<>();
            RegionOutline outline = outline(k);
            for (SeedSource s : sources) {
                out.addAll(s.in(outline));
            }
            return List.copyOf(out);
        });
    }

    private Reading read(Region.Key key) {
        RegionOutline outline = outline(key);
        List<Found> found = new ArrayList<>(reader.finish(draft(key), ahead));
        for (Feature f : extra(key)) {
            found.add(new Found(f, List.of(new Point(f.x(), f.z())), OptionalLong.empty()));
        }
        List<RegionLink> links = new ArrayList<>();
        for (Region.Key other : outline.neighbours()) {
            Optional<Crossing> c = crossing(key, other);
            if (c.isEmpty()) {
                continue;
            }
            Crossing at = c.get();
            Optional<Integer> feature = switch (at.kind()) {
                case PASS -> Optional.of(mark(found, Kind.PASS, at));
                case FORD -> {
                    river(found, at);
                    yield Optional.of(mark(found, Kind.FORD, at));
                }
                case BRIDGE -> {
                    river(found, at);
                    yield Optional.of(mark(found, Kind.BRIDGE, at));
                }
                case SEA -> landing(found, at);
                case OPEN -> Optional.empty();
            };
            links.add(new RegionLink(key, other, at.kind(), at.x(), at.z(), feature));
        }
        return new Reading(List.copyOf(found), found.stream().map(Found::feature).toList(), List.copyOf(links));
    }

    /** How two regions meet, read once for the pair (its river named as the reading first asks for it). */
    private Optional<Crossing> crossing(Region.Key a, Region.Key b) {
        return met.get(Pair.of(a, b), p -> crossingDraft(p).map(d -> crossings.finish(d, ahead)));
    }

    /** The terrain's part of how a pair meets, from the border as the lower one sees it (or the other, if empty). */
    private Optional<RegionCrossings.Draft> crossingDraft(Pair pair) {
        return crossed.get(pair, p -> {
            List<RegionOutline.Step> border = outline(p.lo()).border(p.hi());
            return crossings.draft(border.isEmpty() ? outline(p.hi()).border(p.lo()) : border);
        });
    }

    /**
     * The index of the feature of that kind at the crossing's very point, added if there is none: a pass two regions
     * share is one feature in each, and two passes a step apart stay two.
     */
    private static int mark(List<Found> found, Kind kind, Crossing at) {
        for (int i = 0; i < found.size(); i++) {
            Feature f = found.get(i).feature();
            if (f.is(kind) && f.x() == at.x() && f.z() == at.z()) {
                return i;
            }
        }
        String river = at.river().map(WaterBody::name).orElse("");   // a ford's and a bridge's tag: the river crossed
        found.add(Found.at(kind, "", kind == Kind.PASS ? "" : river, new Point(at.x(), at.z()), id(at)));
        return found.size() - 1;
    }

    /**
     * The river feature a ford or bridge spans. A river along a border can run between the region's lattice points and
     * so not be listed yet: it is added, at the crossing. Empty when the river has no name to go by.
     */
    private static Optional<Integer> river(List<Found> found, Crossing at) {
        if (at.river().isEmpty()) {
            return Optional.empty();
        }
        OptionalLong id = id(at);
        for (int i = 0; i < found.size(); i++) {
            Found f = found.get(i);
            if (f.feature().is(Kind.RIVER) && f.river().equals(id)) {
                return Optional.of(i);
            }
        }
        found.add(Found.at(Kind.RIVER, at.river().get().name(), new Point(at.x(), at.z()), id));
        return Optional.of(found.size() - 1);
    }

    private static OptionalLong id(Crossing at) {
        return at.river().map(b -> OptionalLong.of(b.id())).orElse(OptionalLong.empty());
    }

    /** Where a sea lane leaves from: the harbour nearest the crossing, else the coast; empty for a region with neither. */
    private Optional<Integer> landing(List<Found> found, Crossing at) {
        for (Kind kind : new Kind[] {Kind.HARBOUR, Kind.COAST}) {
            int best = -1;
            double bestD = Double.MAX_VALUE;
            for (int i = 0; i < found.size(); i++) {
                Feature f = found.get(i).feature();
                double d = f.is(kind) ? ball.dist(f.x(), f.z(), at.x(), at.z()) : Double.MAX_VALUE;
                if (d < bestD) {
                    best = i;
                    bestD = d;
                }
            }
            if (best >= 0) {
                return Optional.of(best);
            }
        }
        return Optional.empty();
    }
}

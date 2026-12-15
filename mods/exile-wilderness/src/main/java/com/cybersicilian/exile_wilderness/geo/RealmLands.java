package com.cybersicilian.exile_wilderness.geo;

import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.world.Feature;
import com.cybersicilian.exile.rules.realm.world.Feature.Kind;
import com.cybersicilian.exile.rules.realm.world.Land;
import com.cybersicilian.exile.rules.realm.world.LandSurvey;
import com.cybersicilian.exile.rules.realm.world.LandSurvey.Spot;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * The whole map as the realm history's lands (docs/lore-generation.md § At world creation): every named region of dry
 * ground out to the world's edge, with RegionFeatures' features and links, a free site at each feature a people might
 * settle by and one on the region's open ground, and how many people its ground feeds. A pure function of the seed.
 *
 * <p>The terrain is read region by region on a pool's threads (RegionFeatures.prepare), the rest on the calling thread in
 * the regions' order, so the survey is the same on any number of threads.
 *
 * <p>Regions of water are no lands. Lands that touch the same one are joined across it by sea: each harbour to the
 * nearest other, then whatever still stands apart by its nearest shores, so no people is cut off from the rest.
 */
public final class RealmLands {
    private static final Set<Kind> SETTLED = EnumSet.of(Kind.FORD, Kind.CONFLUENCE, Kind.HARBOUR, Kind.ORE, Kind.CAVE,
            Kind.FLOODPLAIN, Kind.MARSH, Kind.RIVER, Kind.PEAK, Kind.PASS, Kind.CRATER, Kind.STRUCTURE, Kind.LAKE);
    /** People a square kilometre of good ground feeds, and the least and most a land does. */
    private static final double FED = 40;
    private static final int LEAST = 8;
    private static final int MOST = 64;
    /** Free sites at most: the open ground, then features in their order. */
    private static final int SITES = 8;

    private final Geography geo;
    private final RegionFeatures features;
    private final Ball ball;

    private RealmLands(Geography geo, List<SeedSource> sources) {
        this.geo = geo;
        features = new RegionFeatures(geo, sources);
        ball = Ball.of(geo.regions().cells());
    }

    /**
     * Hears how far a survey has gone: first the sweep (places whose region is found, Geography.regionsWithin), then
     * the lands (regions read). Called on the pool's threads, in any order.
     */
    public interface Progress {
        Progress NONE = new Progress() {
            @Override
            public void found(int done, int total) {
            }

            @Override
            public void read(int done, int total) {
            }
        };

        void found(int done, int total);

        void read(int done, int total);
    }

    /** The lands within {@code radius} blocks of the map's middle, on the calling thread alone. */
    public static LandSurvey survey(Geography geo, int radius) {
        return survey(geo, radius, Runnable::run, Progress.NONE);
    }

    /**
     * The lands within {@code radius} blocks of the map's middle, each region's terrain read on one of the pool's
     * threads. Off the server thread: it reads a lot of terrain, and waits for the pool.
     */
    public static LandSurvey survey(Geography geo, int radius, Executor pool, Progress progress) {
        return survey(geo, radius, pool, progress, List.of());
    }

    /**
     * As above, with what else the world plan knows of each region at seed time (#1674): its ore bodies, cave mouths,
     * volcanic ground and other generators' structure starts, each source's features after the region's own.
     */
    public static LandSurvey survey(Geography geo, int radius, Executor pool, Progress progress, List<SeedSource> sources) {
        return new RealmLands(geo, sources).read(radius, pool, progress);
    }

    private LandSurvey read(int radius, Executor pool, Progress progress) {
        List<Region> land = geo.regionsWithin(0, 0, radius, pool, progress::found).stream()
                .filter(r -> !r.kind().water() && !r.key().equals(Regions.BOUNDARY_SEAS)).toList();
        Map<Region.Key, Integer> fed = new ConcurrentHashMap<>();
        AtomicInteger done = new AtomicInteger();
        progress.read(0, land.size());
        CompletableFuture.allOf(land.stream().map(r -> CompletableFuture.runAsync(() -> {
            if (!features.outline(r.key()).points().isEmpty()) {
                features.prepare(r.key());
                fed.put(r.key(), feeds(r));
            }
            progress.read(done.incrementAndGet(), land.size());
        }, pool)).toArray(CompletableFuture[]::new)).join();

        List<Region> regions = land.stream().filter(r -> fed.containsKey(r.key()))
                .sorted((a, b) -> RegionOutline.ORDER.compare(a.key(), b.key())).toList();
        Map<Region.Key, Integer> index = new HashMap<>();
        for (Region r : regions) {
            index.put(r.key(), index.size());
        }
        List<List<Feature>> found = new ArrayList<>();
        List<List<Land.Link>> links = new ArrayList<>();
        for (Region r : regions) {
            found.add(new ArrayList<>(features.features(r.key())));
            List<Land.Link> own = new ArrayList<>();
            for (RegionLink l : features.links(r.key())) {
                Integer to = index.get(l.to());
                if (to != null) {
                    own.add(new Land.Link(new LandId(to), l.crossing(), l.feature()));
                }
            }
            links.add(own);
        }
        sail(regions, found, links);

        List<Land> lands = new ArrayList<>();
        List<Spot> middles = new ArrayList<>();
        List<List<Spot>> slots = new ArrayList<>();
        Set<String> names = new HashSet<>();
        for (int i = 0; i < regions.size(); i++) {
            Region r = regions.get(i);
            String kind = kind(r.kind());
            List<Land.SiteSlot> free = new ArrayList<>(List.of(new Land.SiteSlot(0, kind)));
            List<Spot> at = new ArrayList<>(List.of(new Spot(r.x(), r.z())));
            List<Feature> fs = found.get(i);
            for (int f = 0; f < fs.size() && free.size() < SITES; f++) {
                if (SETTLED.contains(fs.get(f).kind())) {
                    free.add(new Land.SiteSlot(free.size(), kind, Optional.of(f)));
                    at.add(new Spot(fs.get(f).x(), fs.get(f).z()));
                }
            }
            String name = names.add(r.title()) ? r.title() : r.title() + " (" + r.key().id() + ")";
            lands.add(new Land(new LandId(i), r.key().id(), name, r.key().ring(), kind, fed.get(r.key()), links.get(i), free, fs));
            middles.add(new Spot(r.x(), r.z()));
            slots.add(at);
        }
        List<String> rings = new ArrayList<>();
        for (int k = 0; k < geo.regions().cells().ringCount(); k++) {
            rings.add(geo.regions().cells().ringName(k));
        }
        return new LandSurvey(lands, middles, slots, rings);
    }

    /** The kind of land the peoples' tastes name ({@code Culture.prefers}). */
    private static String kind(RegionKind k) {
        return switch (k) {
            case COAST -> "coast";
            case RANGE, FELLS, HILLS -> "ridge";
            case SNOWFIELD -> "snow";
            case WASTE -> "waste";
            case MARSH -> "marsh";
            case WOOD -> "forest";
            default -> "plain";
        };
    }

    /** How many people its ground feeds: its area, a kind of ground counting for how well it farms. Safe on any thread. */
    private int feeds(Region r) {
        RegionSurvey s = RegionSurvey.of(geo.regions().samples(r.key(), geo.terrain()), geo.terrain().seaLevel());
        double good = 0;
        for (RegionSurvey.Share share : s.ground()) {
            good += share.percent() / 100.0 * switch (share.ground()) {
                case OPEN, RIVER -> 1.0;
                case WOOD, SHORE -> 0.7;
                case MARSH -> 0.5;
                case SNOW, DRY -> 0.35;
                case PEAK -> 0.2;
                case OCEAN -> 0;
            };
        }
        double ground = s.area() * ball.keep(r.x(), r.z());
        return (int) Math.max(LEAST, Math.min(MOST, Math.round(ground / 1e6 * good * FED)));
    }

    /** Joins lands by sea: harbours on one water to the nearest, then the parts of the map that are still apart. */
    private void sail(List<Region> regions, List<List<Feature>> found, List<List<Land.Link>> links) {
        int n = regions.size();
        for (int i = 0; i < n; i++) {
            if (landing(found.get(i), Kind.HARBOUR).isEmpty()) {
                continue;
            }
            int best = -1;
            for (int j = 0; j < n; j++) {
                if (j != i && landing(found.get(j), Kind.HARBOUR).isPresent() && !linked(links, i, j)
                        && (best < 0 || apart(regions, i, j) < apart(regions, i, best))) {
                    best = j;
                }
            }
            if (best >= 0) {
                join(found, links, i, best);
            }
        }
        while (true) {
            boolean[] near = reached(links);
            int bi = -1;
            int bj = -1;
            for (int i = 0; i < n; i++) {
                for (int j = 0; j < n; j++) {
                    if (near[i] && !near[j] && (bi < 0 || apart(regions, i, j) < apart(regions, bi, bj))) {
                        bi = i;
                        bj = j;
                    }
                }
            }
            if (bi < 0) {
                return;
            }
            join(found, links, bi, bj);
        }
    }

    private double apart(List<Region> regions, int i, int j) {
        return ball.dist(regions.get(i).x(), regions.get(i).z(), regions.get(j).x(), regions.get(j).z());
    }

    private static boolean linked(List<List<Land.Link>> links, int i, int j) {
        return links.get(i).stream().anyMatch(l -> l.to().v() == j);
    }

    private static void join(List<List<Feature>> found, List<List<Land.Link>> links, int i, int j) {
        links.get(i).add(new Land.Link(new LandId(j), Land.Crossing.SEA, boxed(shore(found.get(i)))));
        links.get(j).add(new Land.Link(new LandId(i), Land.Crossing.SEA, boxed(shore(found.get(j)))));
    }

    private static OptionalInt shore(List<Feature> fs) {
        OptionalInt harbour = landing(fs, Kind.HARBOUR);
        return harbour.isPresent() ? harbour : landing(fs, Kind.COAST);
    }

    private static OptionalInt landing(List<Feature> fs, Kind kind) {
        for (int f = 0; f < fs.size(); f++) {
            if (fs.get(f).is(kind)) {
                return OptionalInt.of(f);
            }
        }
        return OptionalInt.empty();
    }

    private static Optional<Integer> boxed(OptionalInt i) {
        return i.isPresent() ? Optional.of(i.getAsInt()) : Optional.empty();
    }

    /** Which lands the first one can reach. */
    private static boolean[] reached(List<List<Land.Link>> links) {
        boolean[] in = new boolean[links.size()];
        List<Integer> todo = new ArrayList<>();
        if (!links.isEmpty()) {
            in[0] = true;
            todo.add(0);
        }
        while (!todo.isEmpty()) {
            for (Land.Link l : links.get(todo.remove(todo.size() - 1))) {
                if (!in[l.to().v()]) {
                    in[l.to().v()] = true;
                    todo.add(l.to().v());
                }
            }
        }
        return in;
    }
}

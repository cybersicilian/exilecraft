package com.cybersicilian.exile_wilderness.geo;

import com.cybersicilian.exile_wilderness.geo.Terrain.Ground;
import com.cybersicilian.exile_wilderness.geo.drainage.Watercourses;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The named geography of one world: regions, rivers and lakes, and the names of the places that stand in them. Every
 * draw comes from the seed (through the cell layout and the terrain); the names are claimed in the world's NameBook,
 * so no two places share one, and that register is all that is saved (the game keeps it with the world). The caches
 * here only spare the work of reading the terrain twice. The sync calls (worldgen, commands) compute in the caller's thread; the
 * "now" calls (a player walking) start the work on the executor and answer once it is done.
 */
public final class Geography {
    /**
     * Tuning, from geography/overworld.json: region_size (blocks between region sites), region_grid (probes per
     * side), water_step (grid of the river and lake trace), river_cap and lake_cap (most samples a trace takes; a
     * still-water run past lake_cap is open sea), landmark_titles (landmark kind -> title patterns), sea_shape (how a
     * sea region's shape is read: SeaShape) and landmass (how land is traced and sized: Landmass.Config).
     */
    public record Config(int regionSize, int regionGrid, int waterStep, int riverCap, int lakeCap,
                         Map<String, List<String>> landmarkTitles, SeaShape seaShape, Landmass.Config land) {
        public static Config parse(JsonObject o) {
            Map<String, List<String>> titles = new LinkedHashMap<>();
            if (o.has("landmark_titles")) {
                for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("landmark_titles").entrySet()) {
                    List<String> l = new ArrayList<>();
                    e.getValue().getAsJsonArray().forEach(x -> l.add(x.getAsString()));
                    titles.put(e.getKey(), List.copyOf(l));
                }
            }
            return new Config(intOr(o, "region_size", 960), intOr(o, "region_grid", 9), intOr(o, "water_step", 8),
                    intOr(o, "river_cap", 20000), intOr(o, "lake_cap", 2500), Map.copyOf(titles),
                    SeaShape.parse(o.getAsJsonObject("sea_shape")), Landmass.Config.parse(o.getAsJsonObject("landmass")));
        }

        private static int intOr(JsonObject o, String k, int d) {
            return o.has(k) ? o.get(k).getAsInt() : d;
        }
    }

    private static final Pattern TOKEN = Pattern.compile("\\{([a-z]+)}");

    private final long seed;
    private final Regions regions;
    private final Terrain terrain;
    private final Voices voices;
    private final Config config;
    private final Executor executor;
    private final PlannedWater planned;
    private final WaterIndex water;
    private final LandIndex land;
    private final NameBook names;
    private final Map<Region.Key, CompletableFuture<Region>> regionCache = new ConcurrentHashMap<>();
    private final Set<Long> pendingKeys = ConcurrentHashMap.newKeySet();
    private final Map<Long, CompletableFuture<List<String>>> namesCache = new ConcurrentHashMap<>();
    private static final int NAMES_CACHE = 512;

    public Geography(long seed, Cells cells, Terrain terrain, Voices voices, Config config, Executor executor) {
        this(seed, cells, terrain, voices, config, executor, () -> null);
    }

    /** @param planned the drainage plan's streams and lakes, or null while there is none (geo/drainage/Watercourses) */
    public Geography(long seed, Cells cells, Terrain terrain, Voices voices, Config config, Executor executor,
                     Supplier<Watercourses> planned) {
        this(seed, cells, terrain, voices, config, executor, planned, new NameBook());
    }

    /** @param names the world's register of place names, shared by every geography of the world */
    public Geography(long seed, Cells cells, Terrain terrain, Voices voices, Config config, Executor executor,
                     Supplier<Watercourses> planned, NameBook names) {
        this.seed = seed;
        this.names = names;
        this.regions = new Regions(seed, cells, terrain, config.regionSize(), config.regionGrid());
        this.terrain = terrain;
        this.voices = voices;
        this.config = config;
        this.executor = executor;
        this.planned = new PlannedWater(seed, cells, voices, planned, names);
        this.water = new WaterIndex(seed, cells, terrain, voices, config, executor, this.planned, names);
        this.land = new LandIndex(seed, cells, terrain, voices, config.land(), executor, names);
    }

    /** The register every name here is claimed in. */
    public NameBook names() {
        return names;
    }

    public Config config() {
        return config;
    }

    public Regions regions() {
        return regions;
    }

    public Voices voices() {
        return voices;
    }

    /** What the names are read from: ground and height by column. */
    public Terrain terrain() {
        return terrain;
    }

    public Region region(Region.Key key) {
        return regionFuture(key, Runnable::run).join();
    }

    public Region regionAt(int x, int z) {
        return region(regions.keyAt(x, z));
    }

    /**
     * The region key here if it is known, else empty while it is worked out on the executor: for callers on the
     * server thread (a player walking, a map inking), since the first key in new country reads a lot of terrain.
     */
    public Optional<Region.Key> keyNow(int x, int z) {
        Region.Key k = regions.known(x, z);
        if (k != null) {
            return Optional.of(k);
        }
        long cell = regions.cells().cellAt(x, z);
        if (pendingKeys.add(cell)) {
            executor.execute(() -> {
                try {
                    regions.keyAt(x, z);
                } finally {
                    pendingKeys.remove(cell);
                }
            });
        }
        return Optional.ofNullable(regions.known(x, z)); // a direct executor has it already
    }

    /** The region here if it is known, else empty while it is worked out. */
    public Optional<Region> regionNow(int x, int z) {
        Optional<Region.Key> key = keyNow(x, z);
        if (key.isEmpty()) {
            return Optional.empty();
        }
        CompletableFuture<Region> f = regionFuture(key.get(), executor);
        try {
            return Optional.ofNullable(f.getNow(null));
        } catch (RuntimeException failed) {
            return Optional.empty(); // the build failed and was dropped from the cache; the next call tries again
        }
    }

    private CompletableFuture<Region> regionFuture(Region.Key key, Executor ex) {
        return regionFuture(key, ex, () -> regions.build(key, terrain, voices, config.seaShape(), names));
    }

    /** The region, built by build on ex unless it is cached or under way. */
    private CompletableFuture<Region> regionFuture(Region.Key key, Executor ex, Supplier<Region> build) {
        CompletableFuture<Region> f = regionCache.get(key);
        if (f != null) {
            return f;
        }
        CompletableFuture<Region> made = new CompletableFuture<>();
        f = regionCache.putIfAbsent(key, made);
        if (f != null) {
            return f;
        }
        ex.execute(() -> {
            try {
                made.complete(build.get());
            } catch (Throwable t) {
                regionCache.remove(key, made);
                made.completeExceptionally(t);
            }
        });
        return made;
    }

    /** The drainage plan whose streams and lakes this geography names, or empty while there is none. */
    public Optional<Watercourses> watercourses() {
        return Optional.ofNullable(planned.current());
    }

    /** A course or lake of a plan, named as the place index names it: the body waterAt finds on its water. */
    public WaterBody planned(Watercourses plan, Watercourses.Ref ref) {
        return planned.named(plan, ref);
    }

    /** The river or lake whose water is at (x, z), or null (open sea, or dry land). */
    public WaterBody waterAt(int x, int z) {
        return water.at(x, z, true);
    }

    /** As waterAt, with the lookups a survey worked out ahead (the same answers, read sooner). */
    WaterBody waterAt(int x, int z, WaterAhead ahead) {
        return water.at(x, z, true, ahead);
    }

    /** A fresh store for one survey's water lookups worked out ahead, on any thread (WaterAhead). */
    WaterAhead waterAhead() {
        return new WaterAhead(water);
    }

    /** As waterAt, but never waits: empty while a trace is under way. */
    public Optional<WaterBody> waterNow(int x, int z) {
        return Optional.ofNullable(water.at(x, z, false));
    }

    /** The nearest river or lake of that kind within radius blocks, or null. */
    public WaterBody nearest(int x, int z, WaterBody.Kind kind, int radius) {
        return water.near(x, z, kind, radius);
    }

    /** The piece of land (an island, a land) at (x, z), or null on the sea: traced here if need be. */
    public Landmass landAt(int x, int z) {
        return land.at(x, z, true);
    }

    /** As landAt, but never waits: empty while a trace is under way, and on the sea. */
    public Optional<Landmass> landNow(int x, int z) {
        return Optional.ofNullable(land.at(x, z, false));
    }

    /**
     * Whether the region or land recorded under this key ("region:<id>", "land:<key>") is the one (x, z) lies in:
     * false for every other kind of place, and while that is worked out.
     */
    public boolean holds(String key, int x, int z) {
        if (key.startsWith("region:")) {
            return keyNow(x, z).filter(k -> key.equals("region:" + k.id())).isPresent();
        }
        return key.startsWith("land:") && landNow(x, z).filter(l -> key.equals("land:" + l.key())).isPresent();
    }

    /** Every piece of land with a coarse sample within radius of (cx, cz), nearest first: for maps and tours. */
    public List<Landmass> landWithin(int cx, int cz, int radius) {
        return land.within(cx, cz, radius);
    }

    /** The ground here, as the terrain reads it. */
    public Ground ground(int x, int z) {
        return terrain.ground(x, z);
    }

    /**
     * A settlement's name from where it stands: on a river, the river's stem with a crossing form (a village on the
     * Ashbourne is Ashford or Ashbridge); by a lake, the lake's; otherwise a form for its region's ground (a combe in
     * the fells, a hythe on the coast), half the time on the region's own stem. Ordered candidates, best first, so a
     * caller with names already taken can step down the list; a name another place holds in the register is left out.
     */
    public List<String> settlementNames(int x, int z) {
        Region region = regionAt(x, z);
        long h = Seeded.hash(seed, x >> 4, z >> 4, 0x5E77);
        Set<String> out = new LinkedHashSet<>();
        WaterBody river = nearest(x, z, WaterBody.Kind.RIVER, 96);
        if (river == null) {
            river = nearest(x, z, WaterBody.Kind.STREAM, 64); // a village on a brook takes its name as one on a river
        }
        if (river != null) {
            addForms(out, voices.get(river.voice()), "settlement_river", river.stem(), h);
        }
        WaterBody lake = nearest(x, z, WaterBody.Kind.LAKE, 128);
        if (lake != null) {
            addForms(out, voices.get(lake.voice()), "settlement_lake", lake.stem(), h);
        }
        Voice voice = voices.get(region.voice());
        String form = switch (region.kind()) {
            case COAST, SEA, BAY, STRAIT, DEEPS -> "settlement_coast";
            case RANGE, FELLS, HILLS -> "settlement_high";
            case WOOD -> "settlement_wood";
            case MARSH -> "settlement_marsh";
            default -> "settlement";
        };
        String own = voice.word("stem", Seeded.mix(h, 4));
        boolean regionFirst = Seeded.unit(Seeded.mix(h, 5)) < 0.5;
        addForms(out, voice, form, regionFirst ? region.stem() : own, h);
        addForms(out, voice, form, regionFirst ? own : region.stem(), Seeded.mix(h, 6));
        addForms(out, voice, "settlement", own, Seeded.mix(h, 7));
        String owner = townOwner(x, z);
        return out.stream().filter(n -> names.free(n, owner)).toList();
    }

    /** The register's owner key for a town founded at (x, z): its chunk. */
    public static String townOwner(int x, int z) {
        return "town:" + (x >> 4) + "," + (z >> 4);
    }

    /**
     * As settlementNames, but never waits: empty while the names are worked out on the executor (the region and
     * the water round a new place take terrain reads). For callers on the server thread, such as a town founded
     * on a tick, which fall back to a name of their own.
     */
    public List<String> settlementNamesNow(int x, int z) {
        long key = Seeded.pack(x, z);
        CompletableFuture<List<String>> f = namesCache.get(key);
        if (f == null) {
            if (namesCache.size() > NAMES_CACHE) {
                namesCache.clear();
            }
            CompletableFuture<List<String>> made = new CompletableFuture<>();
            f = namesCache.putIfAbsent(key, made);
            if (f == null) {
                f = made;
                executor.execute(() -> {
                    try {
                        made.complete(settlementNames(x, z));
                    } catch (Throwable t) {
                        namesCache.remove(key, made);
                        made.completeExceptionally(t);
                    }
                });
            }
        }
        try {
            return f.getNow(List.of());
        } catch (RuntimeException failed) {
            return List.of(); // dropped from the cache; the next call tries again
        }
    }

    /**
     * A landform site's name (a tor, a crater lake, a warm spring: the microbiome kind is the form's key), in the voice
     * of the region it lies in: "Hazelwynd Tor" on the region's stem a third of the time, else a stem of its own
     * ("Bramley Tarn"), drawn from the seed and the site's chunk and claimed in the register (a taken name takes the
     * next draw). Null when no voice has a form for the kind, so a kind is named by giving it forms in voices.json.
     */
    public String siteName(String kind, int x, int z, Region region) {
        Voice voice = voices.get(region.voice());
        Voice v = voice.hasForm(kind) ? voice : voices.fallback();
        if (!v.hasForm(kind)) {
            return null;
        }
        long h = Seeded.hash(seed, x >> 4, z >> 4, 0x517E);
        String first = Seeded.unit(Seeded.mix(h, 3)) < 0.34 ? region.stem() : voice.word("stem", Seeded.mix(h, 4));
        return names.claim("site:" + kind + ":" + (x >> 4) + "," + (z >> 4), roll -> {
            String s = roll == 0 ? first : voice.word("stem", Seeded.mix(h, 400 + roll));
            return new NameBook.Named(s, Voice.capitalise(v.form(kind, s, roll == 0 ? h : Seeded.mix(h, 500 + roll))));
        }).name();
    }

    private void addForms(Set<String> out, Voice voice, String form, String stem, long h) {
        Voice v = voice.hasForm(form) ? voice : voices.fallback();
        List<String> forms = v.forms().get(form);
        if (forms == null) {
            return;
        }
        int start = Seeded.index(Seeded.mix(h, 77), forms.size());
        for (int i = 0; i < forms.size(); i++) {
            out.add(Voice.capitalise(Voice.apply(forms.get((start + i) % forms.size()), stem)));
        }
    }

    /**
     * A landmark's title from its site, or null when its kind has no sited titles. Patterns take {region} (its name),
     * {on} (the region kind's preposition), {peak}, {river} (a river within 64 blocks), {land} (the island or land it
     * stands on), {stem} and {name} (the landmark's own culture name); a pattern whose places aren't there is skipped.
     */
    public String landmarkTitle(String kind, int x, int z, String ownName, long h) {
        return landmarkTitle(kind, x, z, Map.of("name", ownName == null ? "" : ownName), h);
    }

    /**
     * As above, with the caller's own tokens beside the place's (an adopted structure brings {label} and {own}, its
     * culture title). A pattern naming a token that isn't there is skipped; null when none is left.
     */
    public String landmarkTitle(String kind, int x, int z, Map<String, String> extra, long h) {
        List<String> patterns = config.landmarkTitles().get(kind);
        if (patterns == null || patterns.isEmpty()) {
            return null;
        }
        Region region = regionAt(x, z);
        Map<String, String> tokens = new LinkedHashMap<>();
        extra.forEach((k, v) -> {
            if (v != null && !v.isEmpty()) {
                tokens.put(k, v);
            }
        });
        tokens.put("region", region.name());
        tokens.put("on", region.kind().on);
        tokens.put("stem", region.stem());
        tokens.putIfAbsent("name", region.stem());
        if (region.peak() != null) {
            tokens.put("peak", region.peak().name());
        }
        if (patterns.stream().anyMatch(p -> p.contains("{land}"))) { // traced only when a pattern asks
            Landmass l = landAt(x, z);
            if (l != null) {
                tokens.put("land", l.name());
            }
        }
        if (patterns.stream().anyMatch(p -> p.contains("{river}"))) {
            WaterBody river = nearest(x, z, WaterBody.Kind.RIVER, 64);
            if (river == null) {
                river = nearest(x, z, WaterBody.Kind.STREAM, 48);
            }
            if (river != null) {
                tokens.put("river", river.name());
            }
        }
        List<String> usable = new ArrayList<>();
        for (String p : patterns) {
            if (TOKEN.matcher(p).results().allMatch(m -> tokens.containsKey(m.group(1)))) {
                usable.add(p);
            }
        }
        if (usable.isEmpty()) {
            return null;
        }
        // Claimed, so two landmarks of a kind on one fell take different patterns (or, past those, a numeral). A
        // landmark's h is fixed by its seed, so it is part of the owner.
        return names.claim("landmark:" + kind + ":" + x + "," + z + ":" + Long.toHexString(h), roll -> {
            String p = usable.get(Seeded.index(roll == 0 ? h : Seeded.mix(h, 600 + roll), usable.size()));
            return new NameBook.Named("", Voice.capitalise(TOKEN.matcher(p)
                    .replaceAll(m -> Matcher.quoteReplacement(tokens.get(m.group(1))))));
        }).name();
    }

    /** Every region with land within radius of (cx, cz), nearest first: for the places command and tours. */
    public List<Region> regionsWithin(int cx, int cz, int radius) {
        return regionsWithin(cx, cz, radius, Runnable::run, (done, total) -> {
        });
    }

    /** Hears a count of work done, of how many (called on the pool's threads, in any order). */
    @FunctionalInterface
    public interface Tally {
        void at(int done, int total);
    }

    /**
     * As above, the sweep's region keys found on the pool's threads (a key is pure: Regions.keyAt, the dear part), then
     * each new region's terrain read there too (Regions.draft: its probes and its peak's climb, #2479), and the regions
     * built from those on this one in the sweep's order, so their names are claimed as they would be without a pool.
     * found hears the sweep's places whose key is found, of how many.
     */
    public List<Region> regionsWithin(int cx, int cz, int radius, Executor pool, Tally found) {
        List<int[]> sweep = new ArrayList<>();
        int step = Math.max(32, regions.size() / 6);
        for (int r = 0; r <= radius; r += step) {
            int around = Math.max(1, (int) (2 * Math.PI * r / step));
            for (int i = 0; i < around; i++) {
                double a = 2 * Math.PI * i / around;
                sweep.add(new int[] {cx + (int) (r * Math.cos(a)), cz + (int) (r * Math.sin(a))});
            }
        }
        Region.Key[] keys = new Region.Key[sweep.size()];
        int batch = 16;
        AtomicInteger done = new AtomicInteger();
        found.at(0, keys.length);
        List<CompletableFuture<Void>> work = new ArrayList<>();
        for (int from = 0; from < keys.length; from += batch) {
            int lo = from;
            work.add(CompletableFuture.runAsync(() -> {
                for (int i = lo; i < Math.min(keys.length, lo + batch); i++) {
                    keys[i] = regions.keyAt(sweep.get(i)[0], sweep.get(i)[1]);
                }
                found.at(done.addAndGet(Math.min(keys.length, lo + batch) - lo), keys.length);
            }, pool));
        }
        CompletableFuture.allOf(work.toArray(CompletableFuture[]::new)).join();
        List<Region.Key> distinct = List.copyOf(new LinkedHashSet<>(List.of(keys)));
        Map<Region.Key, CompletableFuture<Regions.Draft>> drafts = new HashMap<>();
        for (Region.Key k : distinct) {
            if (!regionCache.containsKey(k)) {
                drafts.put(k, CompletableFuture.supplyAsync(() -> regions.draft(k, terrain, config.seaShape()), pool));
            }
        }
        CompletableFuture.allOf(drafts.values().toArray(CompletableFuture[]::new)).exceptionally(t -> null).join();
        return distinct.stream().map(k -> {
            CompletableFuture<Regions.Draft> d = drafts.get(k);
            return d == null ? region(k)
                    : regionFuture(k, Runnable::run, () -> regions.build(d.join(), voices, names)).join();
        }).toList();
    }

    /** Every river and lake found on a sweep within radius of (cx, cz), nearest first. */
    public List<WaterBody> waterWithin(int cx, int cz, int radius) {
        return water.within(cx, cz, radius);
    }
}

package com.cybersicilian.exile_wilderness.world.rings;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.geo.Privileged;
import com.cybersicilian.exile_wilderness.world.WildBiomes;
import com.cybersicilian.exile_wilderness.world.sea.BoundarySea;
import com.mojang.serialization.MapCodec;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;

/**
 * The overworld's biome source, wrapped: the climate map (Tectonic's terrain, Terralith's and our biomes, all through
 * TerraBlender) still decides every column, then the ring layout keeps each ring to its own act's biomes.
 *
 * <ul>
 * <li>Oceans, rivers, beaches and cave biomes always pass through, so coasts and caves follow the terrain.</li>
 * <li>A privileged place that names a biome (geography/privileged.json: the Grove of Einhar round the Foundry) has
 * every land column within its radius, before anything below; mountains keep theirs.</li>
 * <li>A land or mountain biome that belongs to a later ring is swapped for an allowed biome of the same kind that
 * fits its climate and ground (ClimateMatch, from niches sampled off the climate map), so the climate map's own
 * pattern stays and only its names change; close fits vary per ecoregion. A biome nothing allowed fits keeps its
 * place unless it gates content: climate wins over the act's palette, never over progression.</li>
 * <li>An allowed biome shares its climate slot (ring data {@code slot_sharing}; docs/biome-expansion.md): the
 * ring's biomes of its kind that fit its niche take turns with it, one per ecoregion (a clump of cells), so a ring
 * shows all of its palette in patches as large as before, and a named region reads as one kind of country. A biome in
 * {@code #exile_wilderness:own_slot} (sub-biomes, showpieces with one site each) keeps its slot and takes no
 * other's.</li>
 * <li>Anchor cells guarantee each ring's gating biomes at least twice. They are sited in the cells whose natural
 * ground suits the biome, and take only the columns it fits; a biome no cell suits is forced onto the nearest
 * cell, and even then never brings snow to rain or rain to snow.</li>
 * <li>A retired biome (the ring data's {@code retired}, mushroom fields since the Foxfire Hollows took their place
 * underground) is swapped for a stand-in in every ring, past the last one too.</li>
 * <li>A merged biome (the ring data's {@code merged}) is read as its survivor before any of the rules above, so its
 * ground goes to the near-twin it duplicated.</li>
 * <li>Beyond the last ring nothing is limited, and past the land's circle every column is the Boundary Seas when
 * the ring data sets boundary_sea (BoundarySea; SeaWiring lowers the terrain there to open sea).</li>
 * <li>Then a sub-biome (ring data {@code sub_biomes}, {@link SubBiomes}, #1670) takes the land columns of its blobs
 * whose biome is one of its parents: a Bluebell Wood inside a forest.</li>
 * <li>Last, above the treeline a land or mountain column takes its altitude band by height (ring data {@code
 * altitude_bands}, {@link AltitudeBands}, #1668): Krummholz, Alpine Tundra, then Summit Scree.</li>
 * </ul>
 *
 * Terrain shape is untouched: biomes don't shape terrain in 1.21, so a mountain stays a mountain whatever it is
 * called, which is why swaps keep to the same kind.
 */
public final class RingBiomeSource extends BiomeSource {
    /**
     * Saved with the climate map inside it, and loaded back as the bare climate map: TerraBlender only fills a plain
     * multi-noise source, so the wrapper is put back on each start by RingInstaller, after TerraBlender has run.
     */
    public static final MapCodec<BiomeSource> CODEC = BiomeSource.CODEC.fieldOf("delegate")
            .xmap(d -> d, s -> s instanceof RingBiomeSource r ? r.delegate : s);

    public enum Kind { LAND, MOUNTAIN, PASS }

    private static final TagKey<Biome> C_CAVE = TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath("c", "is_cave"));
    private static final TagKey<Biome> C_UNDERGROUND = TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath("c", "is_underground"));
    /** Biomes seeded by their own rules, which cross every ring (data/exile_wilderness/tags/worldgen/biome/rings_pass.json). */
    private static final TagKey<Biome> RINGS_PASS = TagKey.create(Registries.BIOME, ExileWilderness.id("rings_pass"));
    private static final TagKey<Biome> C_MOUNTAIN = TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath("c", "is_mountain"));
    /** Biomes that keep their own climate slot and never take another's (data/exile_wilderness/tags/worldgen/biome/own_slot.json). */
    private static final TagKey<Biome> OWN_SLOT = TagKey.create(Registries.BIOME, ExileWilderness.id("own_slot"));

    final BiomeSource delegate;
    final long seed;
    private volatile RingLayout layout;
    private final Map<Holder<Biome>, Kind> kinds = new ConcurrentHashMap<>();
    private final Map<Holder<Biome>, ClimateMatch.Niche> ownNiches = new ConcurrentHashMap<>();
    /** (ring, biome id hash) -> its stand-ins; cleared with each new layout. */
    private final Map<Long, List<Holder<Biome>>> standIns = new ConcurrentHashMap<>();
    /** (ring, biome id hash) -> the biomes sharing its slot, itself first; cleared with each new layout or niches. */
    private final Map<Long, List<Holder<Biome>>> shares = new ConcurrentHashMap<>();
    /** The climate map's possible biomes: only these may be returned, so feature order stays valid. */
    private volatile Set<Holder<Biome>> possible;

    /** The Boundary Seas' biome, or null; in the possible biomes from the start, so feature order covers it. */
    private final Holder<Biome> seaBiome;

    public RingBiomeSource(BiomeSource delegate, long seed, Holder<Biome> seaBiome) {
        this.delegate = delegate;
        this.seed = seed;
        this.seaBiome = seaBiome;
    }

    public BiomeSource delegate() {
        return delegate;
    }

    /** The ring layout, or null before RingInstaller has read the ring data (or when there is none). */
    public RingLayout layout() {
        return layout;
    }

    public long seed() {
        return seed;
    }

    void setLayout(RingLayout layout) {
        standIns.clear();
        shares.clear();
        this.layout = layout;
    }

    /** Each biome's place on the climate map (RingNiches), sampled once per start by RingInstaller. */
    private volatile Map<Holder<Biome>, ClimateMatch.Niche> niches = Map.of();

    void setNiches(Map<Holder<Biome>, ClimateMatch.Niche> niches) {
        standIns.clear();
        shares.clear();
        likeNiches.clear();
        this.niches = Map.copyOf(niches);
    }

    /**
     * Biomes whose ground is read off another's sampled niche (ring data {@code slot_sharing.like}): a biome the
     * climate map rarely or never places (a TerraBlender slot crowded out under Terralith, or a palette-only biome)
     * still shares only the slots whose ground suits it, as its reference's does.
     */
    private volatile Map<Holder<Biome>, Holder<Biome>> like = Map.of();
    private final Map<Holder<Biome>, ClimateMatch.Niche> likeNiches = new ConcurrentHashMap<>();
    private final Map<Holder<Biome>, List<Holder<Biome>>> seaShares = new ConcurrentHashMap<>();

    void setLike(Map<Holder<Biome>, Holder<Biome>> like) {
        standIns.clear();
        shares.clear();
        likeNiches.clear();
        this.like = Map.copyOf(like);
        seaShares.clear();
    }

    /** Sampled niches; a biome the sample never met is missing (use RingNiches.own). */
    public Map<Holder<Biome>, ClimateMatch.Niche> niches() {
        return niches;
    }

    /** The Boundary Seas past the land's circle, or NONE; set by RingInstaller from the ring data. */
    private volatile BoundarySea sea = BoundarySea.NONE;

    void setSea(BoundarySea sea) {
        this.sea = sea;
    }

    public BoundarySea sea() {
        return sea;
    }

    /** Privileged places that lay their own biome over their land, and each one's biome by id; set by RingInstaller. */
    private volatile Privileged.Lookup privileged = Privileged.Lookup.NONE;
    private volatile Map<String, Holder<Biome>> privilegedBiomes = Map.of();

    void setPrivileged(Privileged.Lookup places, Map<String, Holder<Biome>> biomes) {
        this.privilegedBiomes = Map.copyOf(biomes);
        this.privileged = places;
    }

    /** The biome a privileged place lays over this column, or null outside every such place. */
    private Holder<Biome> privilegedAt(int qx, int qz) {
        Privileged.Lookup l = privileged;
        if (l.isEmpty()) {
            return null;
        }
        return l.at((qx << 2) + 2, (qz << 2) + 2).map(p -> privilegedBiomes.get(p.id())).orElse(null);
    }

    @Override
    protected MapCodec<? extends BiomeSource> codec() {
        return CODEC;
    }

    @Override
    protected Stream<Holder<Biome>> collectPossibleBiomes() {
        // Only ever returns biomes the climate map can, so feature and structure caches stay valid; the Boundary Seas'
        // biome too, which carries deep ocean's features in deep ocean's order.
        Stream<Holder<Biome>> own = delegate.possibleBiomes().stream();
        return seaBiome == null ? own : Stream.concat(own, Stream.of(seaBiome)).distinct();
    }

    /** The altitude bands over the treeline (#1668), or NONE; set by RingInstaller from the ring data. */
    private volatile AltitudeBands bands = AltitudeBands.NONE;

    void setBands(AltitudeBands bands) {
        this.bands = bands;
    }

    /** The sub-biomes laid inside their parents (#1670), or NONE; set by RingInstaller from the ring data. */
    private volatile SubBiomes subs = SubBiomes.NONE;

    void setSubs(SubBiomes subs) {
        this.subs = subs;
    }

    /** Latitude climate (#3372), or null when the ring data has no {@code latitude_climate}: the map's own temperature. */
    private volatile com.cybersicilian.exile.rules.world.LatitudeClimate latitude;
    private volatile double latitudeSphere;
    /** The last sampler wrapped and its wrapper, by identity: a level has one, and comparing samplers by value is slow. */
    private volatile Climate.Sampler[] wrapped;

    void setLatitude(com.cybersicilian.exile.rules.world.LatitudeClimate rule, double sphereRadius) {
        this.latitude = sphereRadius > 0 ? rule : null;
        this.latitudeSphere = sphereRadius;
        this.wrapped = null;
    }

    /**
     * The sampler the climate map is read with: {@code sampler} itself, or with latitude in its temperature
     * ({@link LatitudeSampler}). RingInstaller and RingAudit read the map through this too, so the niches are learnt
     * from the same climate the world is laid with.
     */
    public Climate.Sampler climate(Climate.Sampler sampler) {
        com.cybersicilian.exile.rules.world.LatitudeClimate rule = latitude;
        if (rule == null) {
            return sampler;
        }
        Climate.Sampler[] w = wrapped;
        if (w == null || w[0] != sampler) {
            w = new Climate.Sampler[] {sampler, LatitudeSampler.wrap(sampler, rule, latitudeSphere)};
            wrapped = w;
        }
        return w[1];
    }

    @Override
    public Holder<Biome> getNoiseBiome(int qx, int qy, int qz, Climate.Sampler sampler) {
        Holder<Biome> b = columnBiome(qx, qy, qz, sampler);
        AltitudeBands a = bands;
        if (!a.on() || kindOf(b) == Kind.PASS || a.isBand(b)) {
            return b;
        }
        Holder<Biome> band = a.at((qy << 2) + 2, b);
        return band == null ? b : band;
    }

    /** Ring and sub-biome at this position before the altitude palette is applied. */
    public Holder<Biome> columnBiome(int qx, int qy, int qz, Climate.Sampler sampler) {
        Holder<Biome> b = ringed(qx, qy, qz, sampler);
        SubBiomes sub = subs;
        if (sub.on() && kindOf(b) == Kind.LAND) {
            Holder<Biome> in = sub.at((qx << 2) + 2, (qz << 2) + 2, b);
            if (in != null) {
                b = in;
            }
        }
        return b;
    }

    /** The column's biome by the climate map and the rings, before any altitude band. */
    private Holder<Biome> ringed(int qx, int qy, int qz, Climate.Sampler sampler) {
        if (seaBiome != null && sea.sea((qx << 2) + 2, (qz << 2) + 2)) {
            return seaBiome;
        }
        Holder<Biome> b = delegate.getNoiseBiome(qx, qy, qz, climate(sampler));
        RingLayout l = layout;
        if (l == null) {
            return b;
        }
        b = l.merged.getOrDefault(b, b); // a biome folded into its near-twin reads as the twin from here on
        Kind kind = kindOf(b);
        if (kind == Kind.LAND) {
            Holder<Biome> own = privilegedAt(qx, qz);
            if (own != null) {
                return own; // a privileged place's own ground (docs/grove-of-einhar.md), before any anchor or swap
            }
        }
        if (kind == Kind.PASS) {
            List<Holder<Biome>> sea = seaShares(b);
            return sea.size() < 2 ? b : sea.get(l.ecoPick(l.cellAt(qx << 2, qz << 2), sea.size(), 31 + keyHash(b)));
        }
        long cell = l.cellAt(qx << 2, qz << 2);
        RingLayout.Anchor anchor = l.anchors.get(cell);
        if (anchor != null && kindOf(anchor.biome()) == kind && anchorTakes(anchor, nicheOf(b))) {
            return anchor.biome();
        }
        int ring = l.ringOf(cell);
        boolean retired = l.retired.contains(b);
        if (l.rings.isEmpty() || !retired && ring >= l.rings.size()) {
            return b;
        }
        if (!retired && allowedIn(l, ring, b)) {
            List<Holder<Biome>> pool = shares(l, ring, b, kind);
            return pool.size() < 2 ? b : pool.get(l.ecoPick(cell, pool.size(), 29 + keyHash(b)));
        }
        ring = Math.min(ring, l.rings.size() - 1);
        List<Holder<Biome>> options = standIns(l, ring, b, kind);
        if (options.isEmpty()) {
            return b;
        }
        return options.get(l.ecoPick(cell, options.size(), 17 + keyHash(b)));
    }

    /**
     * The biomes that share an allowed biome's climate slot in a ring: itself first, then the ring's other biomes of its
     * kind within the sharing reach of its niche, palette-only ones first and then nearest first, up to the
     * sharing's most. Only itself when it keeps
     * its own slot, when sharing is off, or when nothing else fits.
     */
    private List<Holder<Biome>> shares(RingLayout l, int ring, Holder<Biome> b, Kind kind) {
        RingLayout.Sharing s = l.sharing;
        if (s.most() < 2 || b.is(OWN_SLOT)) {
            return List.of(b);
        }
        return shares.computeIfAbsent(((long) ring << 32) | (keyHash(b) & 0xFFFFFFFFL), k -> {
            // Every biome the ring allows that the climate map can return: listed ones, and unlisted ones from
            // unlisted_from outward.
            List<Holder<Biome>> candidates = possible().stream()
                    .filter(c -> !c.equals(b) && kindOf(c) == kind && !c.is(OWN_SLOT) && allowedIn(l, ring, c))
                    .sorted(Comparator.comparing(RingBiomeSource::keyName))
                    .toList();
            List<Holder<Biome>> pool = new ArrayList<>();
            pool.add(b);
            // Palette-only biomes first: sharing is their only way into the world (#1659).
            pool.addAll(ClimateMatch.within(nicheOf(b), candidates, this::nicheOf, s.reach(), s.most() - 1,
                    c -> c.is(WildBiomes.PALETTE_ONLY)));
            return List.copyOf(pool);
        });
    }

    /** An ocean, and the palette-only seas whose {@code slot_sharing.like} row names it (#1782, #1667): one an ecoregion. */
    private List<Holder<Biome>> seaShares(Holder<Biome> b) {
        return seaShares.computeIfAbsent(b, k -> Stream.concat(Stream.of(k), like.entrySet().stream()
                .filter(e -> e.getValue().equals(k) && kindOf(e.getKey()) == Kind.PASS).map(Map.Entry::getKey)
                .sorted(Comparator.comparing(RingBiomeSource::keyName))).toList());
    }

    private Set<Holder<Biome>> possible() {
        Set<Holder<Biome>> p = possible;
        if (p == null) {
            p = Set.copyOf(delegate.possibleBiomes());
            possible = p;
        }
        return p;
    }

    /**
     * The biomes allowed in a ring that may stand in for {@code b}: of its kind, nearest its climate and ground
     * (ClimateMatch), up to three close fits that all fit, so neighbouring cells vary. When none fits, a biome that gates nothing
     * keeps its place (an empty list): the climate wins over the act's palette. A gating biome is always replaced,
     * so content never comes early.
     */
    private List<Holder<Biome>> standIns(RingLayout l, int ring, Holder<Biome> b, Kind kind) {
        return standIns.computeIfAbsent(((long) ring << 32) | (keyHash(b) & 0xFFFFFFFFL), k -> {
            List<Holder<Biome>> candidates = l.allowed.get(ring).stream()
                    .filter(c -> kindOf(c) == kind && !c.is(OWN_SLOT)) // a band or a sub-biome is laid, never a stand-in
                    .sorted(Comparator.comparing(RingBiomeSource::keyName))
                    .toList();
            ClimateMatch.Niche own = nicheOf(b);
            List<Holder<Biome>> near = ClimateMatch.nearest(own, candidates, this::nicheOf, 3, 0.25);
            List<Holder<Biome>> fitting = near.stream().filter(c -> ClimateMatch.fits(own, nicheOf(c))).toList();
            if (!fitting.isEmpty()) {
                return fitting;
            }
            if (!l.gating.contains(b) && !l.retired.contains(b)) {
                return List.of(); // nothing allowed fits and it gates nothing: it keeps its place
            }
            // A gating biome must give way. Prefer any biome that gates nothing and fits, even one from a later
            // ring's palette; only when none fits does it take the nearest the ring allows.
            List<Holder<Biome>> open = delegate.possibleBiomes().stream()
                    .filter(c -> kindOf(c) == kind && !l.gating.contains(c) && !l.retired.contains(c) && !c.is(OWN_SLOT))
                    .sorted(Comparator.comparing(RingBiomeSource::keyName))
                    .toList();
            List<Holder<Biome>> wider = ClimateMatch.nearest(own, open, this::nicheOf, 3, 0.25).stream()
                    .filter(c -> ClimateMatch.fits(own, nicheOf(c))).toList();
            if (!wider.isEmpty()) {
                return wider;
            }
            // Last resort: the nearest that keeps snow as snow and rain as rain, from the ring's biomes, then any.
            for (List<Holder<Biome>> pool : List.of(candidates, open)) {
                List<Holder<Biome>> same = pool.stream().filter(c -> nicheOf(c).snowy() == own.snowy()).toList();
                List<Holder<Biome>> best = ClimateMatch.nearest(own, same, this::nicheOf, 1, 0);
                if (!best.isEmpty()) {
                    return best;
                }
            }
            return near.isEmpty() ? List.of() : List.of(near.get(0));
        });
    }

    /**
     * The niche sampled from the climate map; else, for a biome set {@code like} another, its own climate on that one's
     * sampled ground; else the biome's own climate alone.
     */
    ClimateMatch.Niche nicheOf(Holder<Biome> b) {
        ClimateMatch.Niche n = niches.get(b);
        if (n != null) {
            return n;
        }
        Holder<Biome> ref = like.get(b);
        ClimateMatch.Niche refNiche = ref == null ? null : niches.get(ref);
        if (refNiche != null) {
            return likeNiches.computeIfAbsent(b, k -> RingNiches.withMap(k, refNiche.map()));
        }
        return ownNiches.computeIfAbsent(b, RingNiches::own);
    }

    /**
     * Whether an anchor takes a column of its kind: one it fits, or, for a forced anchor (no cell suited it), any
     * column where it doesn't bring snow to rain or rain to snow, the one break that is never allowed.
     */
    private boolean anchorTakes(RingLayout.Anchor anchor, ClimateMatch.Niche here) {
        ClimateMatch.Niche want = nicheOf(anchor.biome());
        return ClimateMatch.fits(here, want) || (anchor.forced() && here.snowy() == want.snowy());
    }

    /**
     * How well a cell's sampled columns suit a biome, for anchor siting: each column of its kind that it fits counts
     * 1, a near miss (up to twice the fit limit) 0.1, so a cell with any fitting column scores at least
     * RingLayout.SUITS, and near misses only rank the cells for a forced anchor.
     */
    RingLayout.Suitability suitability(Map<Long, List<Holder<Biome>>> samples) {
        return (cell, biome) -> {
            List<Holder<Biome>> at = samples.get(cell);
            if (at == null || at.isEmpty()) {
                return 0;
            }
            Kind kind = kindOf(biome);
            ClimateMatch.Niche want = nicheOf(biome);
            double score = 0;
            for (Holder<Biome> h : at) {
                if (kindOf(h) != kind) {
                    continue;
                }
                double d = ClimateMatch.distance(nicheOf(h), want);
                score += d <= ClimateMatch.FITS ? 1 : d <= 2 * ClimateMatch.FITS ? 0.1 : 0;
            }
            return score / at.size();
        };
    }

    static String keyName(Holder<Biome> b) {
        return b.unwrapKey().map(k -> k.location().toString()).orElse("");
    }

    /** Stable across runs (a biome's id), unlike a holder's own hash, so the same seed always picks the same. */
    static int keyHash(Holder<Biome> b) {
        return keyName(b).hashCode();
    }

    private static boolean allowedIn(RingLayout l, int ring, Holder<Biome> b) {
        return !l.retired.contains(b) && (l.allowed.get(ring).contains(b) || (ring >= l.unlistedFrom && !l.listed.contains(b)));
    }

    Kind kindOf(Holder<Biome> b) {
        return kinds.computeIfAbsent(b, RingBiomeSource::classify);
    }

    static Kind classify(Holder<Biome> b) {
        if (b.is(BiomeTags.IS_OCEAN) || b.is(BiomeTags.IS_DEEP_OCEAN) || b.is(BiomeTags.IS_RIVER) || b.is(BiomeTags.IS_BEACH)
                || b.is(C_CAVE) || b.is(C_UNDERGROUND) || b.is(RINGS_PASS)) {
            return Kind.PASS;
        }
        if (b.is(BiomeTags.IS_MOUNTAIN) || b.is(C_MOUNTAIN)) {
            return Kind.MOUNTAIN;
        }
        return Kind.LAND;
    }
}

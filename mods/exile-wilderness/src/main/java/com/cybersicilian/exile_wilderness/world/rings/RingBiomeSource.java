package com.cybersicilian.exile_wilderness.world.rings;

import com.mojang.serialization.MapCodec;
import java.util.List;
import java.util.Map;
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
 * <li>A land or mountain biome that belongs to a later ring is swapped for one of this ring's biomes of the same
 * kind, chosen per Voronoi cell, so the swap reads as a region rather than noise.</li>
 * <li>Anchor cells force each ring's guaranteed biomes (the ones that gate content) to appear at least twice, so
 * everything progression needs lies within the last ring, which is the world border (about 10,000 blocks).</li>
 * <li>Beyond the last ring nothing is limited.</li>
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
    private static final TagKey<Biome> C_MOUNTAIN = TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath("c", "is_mountain"));

    final BiomeSource delegate;
    final long seed;
    private volatile RingLayout layout;
    private final Map<Holder<Biome>, Kind> kinds = new ConcurrentHashMap<>();

    public RingBiomeSource(BiomeSource delegate, long seed) {
        this.delegate = delegate;
        this.seed = seed;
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
        this.layout = layout;
    }

    @Override
    protected MapCodec<? extends BiomeSource> codec() {
        return CODEC;
    }

    @Override
    protected Stream<Holder<Biome>> collectPossibleBiomes() {
        // Only ever returns biomes the climate map can, so feature and structure caches stay valid.
        return delegate.possibleBiomes().stream();
    }

    @Override
    public Holder<Biome> getNoiseBiome(int qx, int qy, int qz, Climate.Sampler sampler) {
        Holder<Biome> b = delegate.getNoiseBiome(qx, qy, qz, sampler);
        RingLayout l = layout;
        if (l == null) {
            return b;
        }
        Kind kind = kindOf(b);
        if (kind == Kind.PASS) {
            return b;
        }
        long cell = l.cellAt(qx << 2, qz << 2);
        Holder<Biome> anchor = l.anchors.get(cell);
        if (anchor != null && kindOf(anchor) == kind) {
            return anchor;
        }
        int ring = l.ringOf(cell);
        if (ring >= l.rings.size() || allowedIn(l, ring, b)) {
            return b;
        }
        // Prefer this ring's own biomes of the same kind, then the nearest inner ring that has some.
        for (int k = ring; k >= 0; k--) {
            RingLayout.Ring r = l.rings.get(k);
            List<Holder<Biome>> options = kind == Kind.MOUNTAIN ? r.mountain() : r.land();
            if (!options.isEmpty()) {
                return options.get(l.pick(cell, options.size(), 17 + k));
            }
        }
        return b;
    }

    private static boolean allowedIn(RingLayout l, int ring, Holder<Biome> b) {
        return l.allowed.get(ring).contains(b) || (ring >= l.unlistedFrom && !l.listed.contains(b));
    }

    Kind kindOf(Holder<Biome> b) {
        return kinds.computeIfAbsent(b, RingBiomeSource::classify);
    }

    static Kind classify(Holder<Biome> b) {
        if (b.is(BiomeTags.IS_OCEAN) || b.is(BiomeTags.IS_DEEP_OCEAN) || b.is(BiomeTags.IS_RIVER) || b.is(BiomeTags.IS_BEACH)
                || b.is(C_CAVE) || b.is(C_UNDERGROUND)) {
            return Kind.PASS;
        }
        if (b.is(BiomeTags.IS_MOUNTAIN) || b.is(C_MOUNTAIN)) {
            return Kind.MOUNTAIN;
        }
        return Kind.LAND;
    }
}

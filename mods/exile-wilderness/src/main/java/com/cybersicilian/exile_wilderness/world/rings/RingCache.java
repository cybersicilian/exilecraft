package com.cybersicilian.exile_wilderness.world.rings;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * What RingInstaller works out on a start, kept in the level (#638): every biome's mean climate-map niche and the
 * anchor cells. Both are pure functions of the seed, the ring data and the biome list, so the cache is keyed by a hash
 * of the three and only the first start of a world (or the first after any of them changes) pays for sampling.
 */
final class RingCache extends SavedData {
    static final String NAME = "exile_wilderness_rings";
    static final Factory<RingCache> FACTORY = new Factory<>(RingCache::new, RingCache::load, null);

    long key;
    /** Biome id -> its mean noise parameters on the climate map (ClimateMatch.DIMS values). */
    final Map<ResourceLocation, double[]> means = new HashMap<>();
    /** Anchor cell -> its biome id; forced anchors carry the flag. */
    final Map<Long, ResourceLocation> anchors = new HashMap<>();
    final Map<Long, Boolean> forced = new HashMap<>();

    boolean holds(long key) {
        return this.key == key && !means.isEmpty();
    }

    void store(long key, Map<Holder<Biome>, ClimateMatch.Niche> niches, RingLayout layout) {
        this.key = key;
        means.clear();
        anchors.clear();
        forced.clear();
        niches.forEach((b, n) -> b.unwrapKey().ifPresent(k -> {
            if (n.map() != null) {
                means.put(k.location(), n.map().clone());
            }
        }));
        layout.anchors.forEach((cell, a) -> a.biome().unwrapKey().ifPresent(k -> {
            anchors.put(cell, k.location());
            forced.put(cell, a.forced());
        }));
        setDirty();
    }

    /** The cached niches, each rebuilt from its biome's own climate plus the cached map mean. */
    Map<Holder<Biome>, ClimateMatch.Niche> niches(Registry<Biome> biomes) {
        Map<Holder<Biome>, ClimateMatch.Niche> out = new HashMap<>();
        means.forEach((id, mean) -> holder(biomes, id).ifPresent(h -> out.put(h, RingNiches.withMap(h, mean))));
        return out;
    }

    /** Puts the cached anchors on the layout; returns how many were forced. */
    int anchorsInto(RingLayout layout, Registry<Biome> biomes) {
        anchors.forEach((cell, id) -> holder(biomes, id).ifPresent(h -> {
            RingLayout.Anchor a = new RingLayout.Anchor(h, forced.getOrDefault(cell, false));
            layout.anchors.put(cell, a);
            if (a.forced()) {
                layout.forced.add(a);
            }
        }));
        return layout.forced.size();
    }

    private static Optional<Holder.Reference<Biome>> holder(Registry<Biome> biomes, ResourceLocation id) {
        return biomes.getHolder(ResourceKey.create(Registries.BIOME, id));
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putLong("key", key);
        ListTag m = new ListTag();
        means.forEach((id, mean) -> {
            CompoundTag e = new CompoundTag();
            e.putString("biome", id.toString());
            ListTag v = new ListTag();
            for (double d : mean) {
                v.add(DoubleTag.valueOf(d));
            }
            e.put("mean", v);
            m.add(e);
        });
        tag.put("means", m);
        ListTag a = new ListTag();
        anchors.forEach((cell, id) -> {
            CompoundTag e = new CompoundTag();
            e.putLong("cell", cell);
            e.putString("biome", id.toString());
            e.putBoolean("forced", forced.getOrDefault(cell, false));
            a.add(e);
        });
        tag.put("anchors", a);
        return tag;
    }

    static RingCache load(CompoundTag tag, HolderLookup.Provider registries) {
        RingCache c = new RingCache();
        c.key = tag.getLong("key");
        for (Tag t : tag.getList("means", Tag.TAG_COMPOUND)) {
            CompoundTag e = (CompoundTag) t;
            ListTag v = e.getList("mean", Tag.TAG_DOUBLE);
            double[] mean = new double[v.size()];
            for (int i = 0; i < mean.length; i++) {
                mean[i] = v.getDouble(i);
            }
            c.means.put(ResourceLocation.parse(e.getString("biome")), mean);
        }
        for (Tag t : tag.getList("anchors", Tag.TAG_COMPOUND)) {
            CompoundTag e = (CompoundTag) t;
            c.anchors.put(e.getLong("cell"), ResourceLocation.parse(e.getString("biome")));
            c.forced.put(e.getLong("cell"), e.getBoolean("forced"));
        }
        return c;
    }
}

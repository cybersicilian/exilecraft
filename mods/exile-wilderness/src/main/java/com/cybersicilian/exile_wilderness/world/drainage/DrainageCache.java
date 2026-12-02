package com.cybersicilian.exile_wilderness.world.drainage;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * The land the drainage plan read, kept in the level: each grid cell's surface and rain. Both are pure functions of
 * the seed, the terrain and the plan's grid, so the cache is keyed by a hash of those and only a world's first start
 * (or the first after any of them changes) pays for reading the terrain. The plan itself is solved again on every
 * start from these, in well under a second.
 */
final class DrainageCache extends SavedData {
    static final String NAME = "exile_wilderness_drainage";
    static final Factory<DrainageCache> FACTORY = new Factory<>(DrainageCache::new, DrainageCache::load, null);

    private volatile long key;
    private volatile int[] surface = new int[0];
    private volatile byte[] rain = new byte[0];

    boolean holds(long key, int cells) {
        return this.key == key && surface.length == cells && rain.length == cells;
    }

    int[] surface() {
        return surface.clone();
    }

    float[] rain() {
        byte[] r = rain;
        float[] out = new float[r.length];
        for (int k = 0; k < r.length; k++) {
            out[k] = (r[k] & 0xFF) / 255f;
        }
        return out;
    }

    void store(long key, int[] surface, float[] rain) {
        byte[] r = new byte[rain.length];
        for (int k = 0; k < rain.length; k++) {
            r[k] = (byte) Math.round(Math.max(0, Math.min(1, rain[k])) * 255);
        }
        this.surface = surface.clone();
        this.rain = r;
        this.key = key;
        setDirty();
    }

    static DrainageCache load(CompoundTag tag, HolderLookup.Provider registries) {
        DrainageCache c = new DrainageCache();
        c.key = tag.getLong("key");
        c.surface = tag.getIntArray("surface");
        c.rain = tag.getByteArray("rain");
        return c;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putLong("key", key);
        tag.putIntArray("surface", surface);
        tag.putByteArray("rain", rain);
        return tag;
    }
}

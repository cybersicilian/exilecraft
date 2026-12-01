package com.cybersicilian.exile_wilderness.world.worldmap;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;

/** One biome list shared by every grid of a map (each layer, the volume): an index per biome, from any thread. */
public final class WorldMapBiomes {
    private final Map<Holder<Biome>, Integer> index = new ConcurrentHashMap<>();
    private final List<Holder<Biome>> list = new ArrayList<>();

    public int indexOf(Holder<Biome> biome) {
        Integer i = index.get(biome);
        if (i != null) {
            return i;
        }
        synchronized (list) {
            return index.computeIfAbsent(biome, b -> {
                list.add(b);
                return list.size() - 1;
            });
        }
    }

    public List<Holder<Biome>> all() {
        synchronized (list) {
            return List.copyOf(list);
        }
    }
}

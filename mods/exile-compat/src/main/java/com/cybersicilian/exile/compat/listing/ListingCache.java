package com.cybersicilian.exile.compat.listing;

import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

/**
 * One {@link ResourceManager#listResources} walk per directory per reload, for mods that list a whole directory once
 * per key and filter it down to that key's file. Each walk visits every namespace of every pack on disk and in every
 * jar, so doing it once per registry entry is quadratic in a large pack (NTGL, #1072).
 *
 * <p>Keyed by the manager instance: a reload builds a new manager, so a cached listing never outlives its reload, and the
 * weak key lets the old one go. Safe to call from the parallel reload workers. The result is exactly what
 * {@code manager.listResources(directory, filter)} returns, since that applies the filter after the same walk.
 */
public final class ListingCache {
    private static final Map<ResourceManager, Map<String, Map<ResourceLocation, Resource>>> LISTINGS =
            Collections.synchronizedMap(new WeakHashMap<>());

    private ListingCache() {
    }

    public static Map<ResourceLocation, Resource> list(ResourceManager manager, String directory,
            Predicate<ResourceLocation> filter) {
        Map<String, Map<ResourceLocation, Resource>> byDirectory =
                LISTINGS.computeIfAbsent(manager, m -> new ConcurrentHashMap<>());
        Map<ResourceLocation, Resource> all =
                byDirectory.computeIfAbsent(directory, d -> manager.listResources(d, location -> true));
        Map<ResourceLocation, Resource> matching = new TreeMap<>();
        all.forEach((location, resource) -> {
            if (filter.test(location)) {
                matching.put(location, resource);
            }
        });
        return matching;
    }
}

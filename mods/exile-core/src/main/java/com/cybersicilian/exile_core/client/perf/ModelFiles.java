package com.cybersicilian.exile_core.client.perf;

import com.cybersicilian.exile_core.mixin.compat.modernfix.ResourceAccess;
import com.google.common.collect.Maps;
import it.unimi.dsi.fastutil.HashCommon;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.AbstractSet;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.NoSuchElementException;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceMetadata;

/**
 * Read-only membership and ordered iteration for ModernFix's private model file listing.
 * Its parser only opens a resource on cache miss. Never substitute this for a public resource map.
 */
public final class ModelFiles extends AbstractSet<ResourceLocation> {
    private static final String PREFIX = "models/";
    private static final String SUFFIX = ".json";
    private sealed interface Row permits Origin, Original {}
    private record Origin(Path root, String namespace, PackResources pack) implements Row {}
    private record Original(ResourceLocation id, Resource resource) implements Row {}

    private final Row[] rows;
    private final int[] offsets;
    private final int[] slots;
    private final byte[] names;

    /** Source must be the frozen, already overlaid listing. Other suppliers keep their exact resource. */
    public static Map<ResourceLocation, Resource> compact(Map<ResourceLocation, Resource> source) {
        if (source.size() < 4096) return source;
        long bytes = 0;
        int files = 0;
        for (var e : source.entrySet()) {
            var id = e.getKey();
            if (file(id, e.getValue()) == null) continue;
            bytes += id.getPath().length() - PREFIX.length() - SUFFIX.length();
            files++;
        }
        if (files < source.size() / 2 || bytes > Integer.MAX_VALUE - 8) return source;
        var keys = new ModelFiles(source, (int) bytes);
        return Maps.asMap(Collections.unmodifiableSet(keys), keys::resolve);
    }

    private static ModelFile file(ResourceLocation id, Resource value) {
        if (value.getClass() != Resource.class || !(value instanceof ResourceAccess access)
                || access.exile$modelMetadata() != ResourceMetadata.EMPTY_SUPPLIER
                || !(access.exile$modelStream() instanceof ModelFile file)) return null;
        String path = id.getPath();
        return path.equals(file.path()) && path.startsWith(PREFIX) && path.endsWith(SUFFIX)
                && ResourceLocation.isValidPath(path) ? file : null;
    }

    private ModelFiles(Map<ResourceLocation, Resource> source, int length) {
        rows = new Row[source.size()];
        offsets = new int[rows.length + 1];
        slots = new int[HashCommon.arraySize(rows.length, 0.70f)];
        names = new byte[length];
        var roots = new IdentityHashMap<Path, Origin>();
        int row = 0, cursor = 0;
        for (var e : source.entrySet()) {
            var id = e.getKey();
            var resource = e.getValue();
            var file = file(id, resource);
            if (file == null) {
                rows[row] = new Original(id, resource);
            } else {
                var origin = roots.get(file.root());
                if (origin == null || origin.pack != resource.source() || !origin.namespace.equals(id.getNamespace())) {
                    origin = new Origin(file.root(), id.getNamespace(), resource.source());
                    roots.put(file.root(), origin);
                }
                rows[row] = origin;
                String path = id.getPath();
                for (int i = PREFIX.length(); i < path.length() - SUFFIX.length(); i++) {
                    names[cursor++] = (byte) path.charAt(i);
                }
            }
            int slot = HashCommon.mix(id.hashCode()) & (slots.length - 1);
            while (slots[slot] != 0) slot = (slot + 1) & (slots.length - 1);
            slots[slot] = ++row;
            offsets[row] = cursor;
        }
    }

    private int find(ResourceLocation id) {
        int mask = slots.length - 1;
        for (int slot = HashCommon.mix(id.hashCode()) & mask; slots[slot] != 0; slot = (slot + 1) & mask) {
            int row = slots[slot] - 1;
            if (rows[row] instanceof Original original) {
                if (original.id.equals(id)) return row;
            } else if (((Origin) rows[row]).namespace.equals(id.getNamespace()) && matches(row, id.getPath())) {
                return row;
            }
        }
        return -1;
    }

    private boolean matches(int row, String path) {
        int start = offsets[row], end = offsets[row + 1];
        if (path.length() != PREFIX.length() + end - start + SUFFIX.length()
                || !path.startsWith(PREFIX) || !path.endsWith(SUFFIX)) return false;
        for (int p = start; p < end; p++) {
            if (names[p] != path.charAt(PREFIX.length() + p - start)) return false;
        }
        return true;
    }

    private Resource resolve(ResourceLocation id) {
        // Maps.asMap only invokes the function after membership was established.
        var row = rows[find(id)];
        if (row instanceof Original original) return original.resource;
        var origin = (Origin) row;
        return new Resource(origin.pack, new ModelFile(origin.root, id.getPath()));
    }

    @Override public int size() { return rows.length; }

    @Override public boolean contains(Object key) {
        return key instanceof ResourceLocation id && find(id) >= 0;
    }

    @Override public Iterator<ResourceLocation> iterator() {
        return new Iterator<>() {
            int next;
            @Override public boolean hasNext() { return next < rows.length; }
            @Override public ResourceLocation next() {
                if (!hasNext()) throw new NoSuchElementException();
                int row = next++;
                if (rows[row] instanceof Original original) return original.id;
                String name = new String(names, offsets[row], offsets[row + 1] - offsets[row], StandardCharsets.US_ASCII);
                return ResourceLocation.fromNamespaceAndPath(((Origin) rows[row]).namespace, PREFIX + name + SUFFIX);
            }
        };
    }
}

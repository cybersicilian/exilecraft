package com.cybersicilian.exile_core.client.perf;

import com.cybersicilian.exile_core.mixin.compat.modernfix.ResourceAccess;
import com.google.common.collect.Maps;
import it.unimi.dsi.fastutil.HashCommon;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.AbstractSet;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceMetadata;

/**
 * Read-only membership and ordered iteration for ModernFix's private model and blockstate listings.
 * Its parser only opens a resource on cache miss. Never substitute this for a public resource map.
 */
public final class ModelFiles extends AbstractSet<ResourceLocation> {
    private static final String MODELS = "models/";
    private static final String STATES = "blockstates/";
    private static final String SUFFIX = ".json";
    // Bytes 0 and 1 cannot occur in a validated ResourceLocation path.
    private static final String[] DIRECTORIES = {"block/", "item/"};
    private final boolean encodeDirectories;
    private final String prefix;
    private sealed interface Row permits Origin, Original, Namespace {
        String namespace();
    }
    private record Namespace(String namespace) implements Row {}
    private record Origin(Path root, String namespace, PackResources pack) implements Row {}
    private record Original(ResourceLocation id, Resource resource) implements Row {
        @Override public String namespace() { return id.getNamespace(); }
    }

    private final Row[] rows;
    private final int[] offsets;
    private final int[] slots;
    private final byte[] names;

    /** Source must be the frozen, already overlaid listing. Other suppliers keep their exact resource. */
    public static Map<ResourceLocation, Resource> compact(Map<ResourceLocation, Resource> source) {
        if (source.size() < 4096) return source;
        long bytes = 0;
        int files = 0;
        boolean encode = (Boolean.getBoolean("exilecraft.compact") || Boolean.getBoolean("exilecraft.experiment.shared"))
                && Boolean.getBoolean("exilecraft.experiment.modelPrefixes");
        for (var e : source.entrySet()) {
            var id = e.getKey();
            if (file(id, e.getValue()) == null) continue;
            bytes += id.getPath().length() - MODELS.length() - SUFFIX.length();
            if (encode) {
                int token = directory(id.getPath());
                if (token >= 0) bytes -= DIRECTORIES[token].length() - 1;
            }
            files++;
        }
        if (files < source.size() / 2 || bytes > Integer.MAX_VALUE - 8) return source;
        var keys = new ModelFiles(source, (int) bytes, encode);
        return Maps.asMap(Collections.unmodifiableSet(keys), keys::resolve);
    }

    private static int directory(String path) {
        for (int i = 0; i < DIRECTORIES.length; i++) {
            if (path.startsWith(DIRECTORIES[i], MODELS.length())) return i;
        }
        return -1;
    }

    private static ModelFile file(ResourceLocation id, Resource value) {
        if (value.getClass() != Resource.class || !(value instanceof ResourceAccess access)
                || access.exile$modelMetadata() != ResourceMetadata.EMPTY_SUPPLIER
                || !(access.exile$modelStream() instanceof ModelFile file)) return null;
        String path = id.getPath();
        return path.equals(file.path()) && path.startsWith(MODELS) && path.endsWith(SUFFIX)
                && ResourceLocation.isValidPath(path) ? file : null;
    }

    /** Only the immutable filenames are replaced. ModernFix still resolves the complete resource stack. */
    public static Set<ResourceLocation> compactStates(Set<ResourceLocation> frozen) {
        if (frozen.size() < 4096) return frozen;
        long bytes = 0;
        for (var id : frozen) {
            String path = id.getPath();
            if (!path.startsWith(STATES) || !path.endsWith(SUFFIX) || !ResourceLocation.isValidPath(path)
                    || !ResourceLocation.isValidNamespace(id.getNamespace())) return frozen;
            bytes += path.length() - STATES.length() - SUFFIX.length();
        }
        if (bytes > Integer.MAX_VALUE - 8) return frozen;
        var keys = new ModelFiles(STATES, frozen.size(), (int) bytes, false);
        var namespaces = new HashMap<String, Namespace>();
        int row = 0;
        for (var id : frozen) {
            keys.rows[row] = namespaces.computeIfAbsent(id.getNamespace(), Namespace::new);
            keys.index(row++, id);
        }
        return Collections.unmodifiableSet(keys);
    }

    private ModelFiles(String prefix, int size, int length, boolean encode) {
        encodeDirectories = encode;
        this.prefix = prefix;
        rows = new Row[size];
        offsets = new int[size + 1];
        slots = new int[HashCommon.arraySize(size, 0.70f)];
        names = new byte[length];
    }

    private ModelFiles(Map<ResourceLocation, Resource> source, int length, boolean encode) {
        this(MODELS, source.size(), length, encode);
        var roots = new IdentityHashMap<Path, Origin>();
        int row = 0;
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
            }
            index(row++, id);
        }
    }

    private void index(int row, ResourceLocation id) {
        int cursor = offsets[row];
        if (!(rows[row] instanceof Original)) {
            String path = id.getPath();
            int begin = prefix.length();
            int token = encodeDirectories ? directory(path) : -1;
            if (token >= 0) {
                names[cursor++] = (byte) token;
                begin += DIRECTORIES[token].length();
            }
            for (int i = begin; i < path.length() - SUFFIX.length(); i++) {
                names[cursor++] = (byte) path.charAt(i);
            }
        }
        int slot = HashCommon.mix(id.hashCode()) & (slots.length - 1);
        while (slots[slot] != 0) slot = (slot + 1) & (slots.length - 1);
        slots[slot] = row + 1;
        offsets[row + 1] = cursor;
    }

    private int find(ResourceLocation id) {
        int mask = slots.length - 1;
        for (int slot = HashCommon.mix(id.hashCode()) & mask; slots[slot] != 0; slot = (slot + 1) & mask) {
            int row = slots[slot] - 1;
            if (rows[row] instanceof Original original) {
                if (original.id.equals(id)) return row;
            } else if (rows[row].namespace().equals(id.getNamespace()) && matches(row, id.getPath())) {
                return row;
            }
        }
        return -1;
    }

    private boolean matches(int row, String path) {
        int start = offsets[row], end = offsets[row + 1];
        int begin = prefix.length();
        if (encodeDirectories && start < end && names[start] < DIRECTORIES.length) {
            String directory = DIRECTORIES[names[start++]];
            if (!path.startsWith(directory, begin)) return false;
            begin += directory.length();
        }
        if (path.length() != begin + end - start + SUFFIX.length()
                || !path.startsWith(prefix) || !path.endsWith(SUFFIX)) return false;
        for (int p = start; p < end; p++) {
            if (names[p] != path.charAt(begin + p - start)) return false;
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
                int start = offsets[row], end = offsets[row + 1];
                String directory = encodeDirectories && start < end && names[start] < DIRECTORIES.length
                        ? DIRECTORIES[names[start++]] : "";
                String name = new String(names, start, end - start, StandardCharsets.US_ASCII);
                return ResourceLocation.fromNamespaceAndPath(rows[row].namespace(), prefix + directory + name + SUFFIX);
            }
        };
    }
}

package com.cybersicilian.exile_core.client.optional;

import java.nio.charset.StandardCharsets;
import java.util.AbstractList;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.RandomAccess;
import net.mehvahdjukaar.moonlight.api.misc.ResourceLocationSearchTrie;
import net.minecraft.resources.ResourceLocation;

/**
 * Immutable snapshot of Moonlight 3.8.5's private, build-once disk index. Its getResource
 * only checks search(folder).isEmpty(), and listings walk that same result in trie order.
 * Keep the encounter order and exact folder boundaries without copying a subtree per hit.
 */
public final class GeneratedFolders extends ResourceLocationSearchTrie {
    private final Map<String, List<ResourceLocation>> listings = new HashMap<>();
    private final List<String> namespaces;

    public static ResourceLocationSearchTrie freeze(ResourceLocationSearchTrie source) {
        if (source.getClass() != ResourceLocationSearchTrie.class) return source;
        var ids = source.search(List.of());
        if (ids.size() < 4096 || ids.stream().noneMatch(id -> id.getNamespace().equals("everycomp"))) return source;
        return new GeneratedFolders(source, ids);
    }

    private GeneratedFolders(ResourceLocationSearchTrie source, Collection<ResourceLocation> ids) {
        // Preserve even the library's empty-string split semantics for getNamespaces.
        namespaces = List.copyOf(source.listFolders(""));
        var shared = new HashMap<String, String>();
        var ordered = new ArrayList<ResourceLocation>(ids.size());
        var ranges = new HashMap<String, int[]>();
        int start = 0;
        String previous = null;
        for (var id : ids) {
            String folder = getResPath(id);
            if (!folder.equals(previous)) {
                if (previous != null) include(ranges, previous, start, ordered.size());
                start = ordered.size();
                previous = folder;
            }
            String ns = shared.computeIfAbsent(id.getNamespace(), key -> key);
            ordered.add(ResourceLocation.fromNamespaceAndPath(ns, id.getPath()));
        }
        include(ranges, previous, start, ordered.size());
        var all = files(ordered);
        ranges.forEach((folder, range) -> listings.put(folder, all.subList(range[0], range[1])));
        listings.put("/", all);
    }

    private static List<ResourceLocation> files(List<ResourceLocation> ordered) {
        if (!Boolean.getBoolean("exilecraft.optimize.generatedNames"))
            return List.copyOf(ordered);
        long bytes = 0;
        for (var id : ordered) {
            String path = id.getPath();
            if (!ResourceLocation.isValidPath(path) || !ResourceLocation.isValidNamespace(id.getNamespace()))
                return List.copyOf(ordered);
            bytes += path.length() - path.lastIndexOf('/') - 1;
        }
        if (bytes > Integer.MAX_VALUE - 8) return List.copyOf(ordered);
        return Collections.unmodifiableList(new Names(ordered, (int) bytes));
    }

    // Folder existence checks need only the range. Materialize immutable identifiers
    // during actual listings. No decompression, shared cursor or retained listing.
    private static final class Names extends AbstractList<ResourceLocation> implements RandomAccess {
        private record Folder(String namespace, String prefix) {}
        private final Folder[] folders;
        private final int[] offsets;
        private final byte[] names;

        Names(List<ResourceLocation> ids, int bytes) {
            folders = new Folder[ids.size()];
            offsets = new int[ids.size() + 1];
            names = new byte[bytes];
            Folder folder = null;
            int cursor = 0;
            for (int i = 0; i < ids.size(); i++) {
                var id = ids.get(i);
                String path = id.getPath();
                int start = path.lastIndexOf('/') + 1;
                if (folder == null || !folder.namespace.equals(id.getNamespace())
                        || folder.prefix.length() != start || !path.startsWith(folder.prefix))
                    folder = new Folder(id.getNamespace(), path.substring(0, start));
                folders[i] = folder;
                offsets[i] = cursor;
                // ResourceLocation paths are validated ASCII.
                for (int j = start; j < path.length(); j++) names[cursor++] = (byte) path.charAt(j);
            }
            offsets[ids.size()] = cursor;
        }

        @Override public int size() { return folders.length; }

        @Override public ResourceLocation get(int i) {
            var folder = folders[i];
            String file = new String(names, offsets[i], offsets[i + 1] - offsets[i], StandardCharsets.US_ASCII);
            return ResourceLocation.fromNamespaceAndPath(folder.namespace, folder.prefix + file);
        }
    }

    // SearchTrie emits a node's files, then each complete child subtree. No sorting.
    private static void include(Map<String, int[]> ranges, String path, int start, int end) {
        while (true) {
            ranges.computeIfAbsent(path, key -> new int[]{start, end})[1] = end;
            int slash = path.lastIndexOf('/');
            if (slash < 0) return;
            path = path.substring(0, slash);
        }
    }

    @Override public Collection<String> listFolders(String path) {
        return path.isEmpty() ? namespaces : super.listFolders(path);
    }

    @Override public Collection<ResourceLocation> search(String path) {
        int end = path.length();
        while (end > 1 && path.charAt(end - 1) == '/') end--;
        return listings.getOrDefault(path.substring(0, end), List.of());
    }
}

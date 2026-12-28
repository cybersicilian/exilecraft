package com.cybersicilian.exile_core.client.optional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
        var all = List.copyOf(ordered);
        ranges.forEach((folder, range) -> listings.put(folder, all.subList(range[0], range[1])));
        listings.put("/", all);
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

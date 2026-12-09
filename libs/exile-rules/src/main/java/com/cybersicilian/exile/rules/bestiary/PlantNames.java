package com.cybersicilian.exile.rules.bestiary;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * A plant's scientific name for any of its blocks or items, from the herbarium's ids ({@code tools/bestiary/flora.csv}):
 * the id itself, or the plant it is a part, pot or re-skin of. Every part of a tree shares its stem ("oak" in
 * {@code oak_leaves}, {@code stripped_oak_wood}, {@code potted_oak_sapling}, {@code dynamictrees:oak_branch}), so the
 * herbarium names one sapling, seed or log and the whole tree carries the name: its leaves, wood, branches, seeds and
 * pots, in the world (Jade's panel) and in the hand (the item's tooltip).
 *
 * <p>A stem is looked up in order: in the id's own namespace (with words dropped from the front, then the back, for
 * names that wrap the tree's: dtterralith's {@code dark_oak_jacaranda_leaves} are a jacaranda's); then as the whole stem
 * in any namespace, when only one plant there has it (Exile Core's Dynamic Trees {@code aspen_branch} is Blooming
 * Nature's aspen); then among vanilla's trees, which the variant mods re-skin (Chipped's {@code bundled_oak_log},
 * Quark's {@code hollow_birch_log}, dtterralith's {@code birch_conifer_leaves}). Pure Java: Exile Core's client builds it
 * from {@code assets/exile_core/systema.json}, and {@code gen_systema.py} mirrors it for its coverage list.
 */
public final class PlantNames {
    /** Prefixes that leave the plant as it was: a pot around it, the bark off it. */
    static final List<String> PREFIXES = List.of("potted_", "stripped_");
    /** Endings that name a part of a tree (or a mushroom's stem): the stem is what comes before. */
    static final List<String> PARTS = List.of("_leaves", "_log", "_wood", "_branch", "_sapling", "_seed", "_hyphae", "_stem");
    /** The namespace whose trees the variant mods re-skin. */
    static final String VANILLA = "minecraft";

    private final Map<String, String> ids;
    /** "namespace:stem" to its taxon, from every tree part the herbarium names; ambiguous stems are left out. */
    private final Map<String, String> stems;
    /** A bare stem to its taxon, where only one taxon has it across every namespace. */
    private final Map<String, String> anywhere;

    /** @param ids the herbarium: item or block id ("minecraft:oak_sapling") to its taxon. */
    public PlantNames(Map<String, String> ids) {
        this.ids = Map.copyOf(ids);
        Map<String, String> byNs = new HashMap<>(), bare = new HashMap<>();
        Set<String> clashNs = new HashSet<>(), clashBare = new HashSet<>();
        for (Map.Entry<String, String> e : ids.entrySet()) {
            int colon = e.getKey().indexOf(':');
            if (colon < 0) continue;
            String stem = stem(e.getKey().substring(colon + 1));
            if (stem == null) continue;
            put(byNs, clashNs, e.getKey().substring(0, colon) + ":" + stem, e.getValue());
            put(bare, clashBare, stem, e.getValue());
        }
        clashNs.forEach(byNs::remove);
        clashBare.forEach(bare::remove);
        this.stems = Map.copyOf(byNs);
        this.anywhere = Map.copyOf(bare);
    }

    private static void put(Map<String, String> into, Set<String> clashes, String key, String taxon) {
        String was = into.putIfAbsent(key, taxon);
        if (was != null && !was.equals(taxon)) clashes.add(key);
    }

    /** The plant's taxon for a block or item id ({@code "ns:path"}); {@code null} when the herbarium has none. */
    public String taxon(String id) {
        String named = ids.get(id);
        if (named != null) return named;
        int colon = id.indexOf(':');
        if (colon < 0) return null;
        String ns = id.substring(0, colon), path = bare(id.substring(colon + 1));
        named = ids.get(ns + ":" + path); // a potted flower, a stripped log the herbarium names itself
        if (named != null) return named;
        String stem = stem(path);
        if (stem == null) return null;
        named = shortened(ns, stem);
        if (named == null) named = anywhere.get(stem);
        if (named == null && !ns.equals(VANILLA)) named = shortened(VANILLA, stem);
        return named;
    }

    /** The stem in one namespace: whole, then with words dropped from the front, then from the back. */
    private String shortened(String ns, String stem) {
        for (String s : candidates(stem)) {
            String named = stems.get(ns + ":" + s);
            if (named != null) return named;
        }
        return null;
    }

    static List<String> candidates(String stem) {
        String[] w = stem.split("_");
        List<String> out = new ArrayList<>(List.of(stem));
        for (int i = 1; i < w.length; i++) out.add(String.join("_", List.of(w).subList(i, w.length)));
        for (int j = w.length - 1; j > 0; j--) out.add(String.join("_", List.of(w).subList(0, j)));
        return out;
    }

    /** The path with its pot and bark prefixes taken off. */
    static String bare(String path) {
        for (boolean again = true; again; ) {
            again = false;
            for (String p : PREFIXES) {
                if (path.startsWith(p)) { path = path.substring(p.length()); again = true; }
            }
        }
        return path;
    }

    /** A tree part's stem ({@code stripped_oak_wood} to {@code oak}); {@code null} when the path names no part. */
    static String stem(String path) {
        String p = bare(path);
        for (String part : PARTS) {
            if (p.endsWith(part) && p.length() > part.length()) return p.substring(0, p.length() - part.length());
        }
        return null;
    }
}

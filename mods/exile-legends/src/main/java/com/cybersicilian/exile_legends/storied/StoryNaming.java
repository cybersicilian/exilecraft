package com.cybersicilian.exile_legends.storied;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The name an item earns from its deeds (Living world tab, idea 2). A boss with a signature name gives it that name
 * ("Bellbreaker" for the Tolling Ring); otherwise the name is the item's material word and a deed word, picked
 * steadily from what it did, so the same deeds always give the same name. The word lists are data
 * (data/&lt;ns&gt;/legends/naming/*.json). No Minecraft types.
 */
public final class StoryNaming {
    private StoryNaming() {}

    /**
     * @param signatures      entity type id to a whole name, for bosses that name what kills them
     * @param materials       material token (as it appears in item ids: "iron", "diamond") to its word ("Iron")
     * @param deedWords       endings joined onto the material word ("bane" gives "Ironbane"); a leading space
     *                        keeps them apart ("Iron Oath")
     * @param defaultMaterial the material word when the item's id has no known material
     */
    public record Table(Map<String, String> signatures, Map<String, String> materials, List<String> deedWords,
                        String defaultMaterial) {
        public static final Table EMPTY = new Table(Map.of(), Map.of(), List.of("bane"), "Old");

        public Table {
            signatures = Map.copyOf(signatures);
            materials = Map.copyOf(materials);
            deedWords = deedWords.isEmpty() ? List.of("bane") : List.copyOf(deedWords);
            defaultMaterial = defaultMaterial == null || defaultMaterial.isEmpty() ? "Old" : defaultMaterial;
        }
    }

    /** The material token in an item id's path ("iron_sword" gives "iron"); the longest match wins; "" if none. */
    public static String materialOf(String itemPath, Iterable<String> materialKeys) {
        String padded = "_" + itemPath + "_";
        String best = "";
        for (String key : materialKeys) {
            if (key.length() > best.length() && padded.contains("_" + key + "_")) best = key;
        }
        return best;
    }

    /** The boss with a signature name this item brought down most often (earliest first on a tie), or null. */
    public static String signature(Story story, Map<String, String> signatures) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (Story.Deed d : story.deeds()) {
            if (signatures.containsKey(d.target())) counts.merge(d.target(), 1, Integer::sum);
        }
        String best = null;
        int most = 0;
        for (Map.Entry<String, Integer> e : counts.entrySet()) {
            if (e.getValue() > most) {
                best = e.getKey();
                most = e.getValue();
            }
        }
        return best == null ? null : signatures.get(best);
    }

    /** The earned name for an item with this story and id path. */
    public static String name(Story story, String itemPath, Table table) {
        String sig = signature(story, table.signatures());
        if (sig != null) return sig;
        String token = materialOf(itemPath, table.materials().keySet());
        String material = token.isEmpty() ? table.defaultMaterial() : table.materials().get(token);
        int h = 17;
        for (Story.Deed d : story.deeds()) h = 31 * h + d.target().hashCode() * 7 + d.name().hashCode();
        String word = table.deedWords().get(Math.floorMod(h, table.deedWords().size()));
        return material + word;
    }

    /** Builds a table from parsed JSON-like maps (the reload listener's input), merging several files in order. */
    public static Table merge(List<Table> parts) {
        Map<String, String> sig = new HashMap<>();
        Map<String, String> mat = new HashMap<>();
        java.util.List<String> words = new java.util.ArrayList<>();
        String def = null;
        for (Table t : parts) {
            sig.putAll(t.signatures());
            mat.putAll(t.materials());
            for (String w : t.deedWords()) if (!words.contains(w)) words.add(w);
            def = t.defaultMaterial();
        }
        return new Table(sig, mat, words, def);
    }
}

package com.cybersicilian.exile.rules.bestiary;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * What belongs with what in the Herbarium: the unlisted parts of a listed plant ({@link #parts}), so a tree is known by
 * its leaves and its log as well as its sapling; the {@linkplain #looks other looks} of a plant or a rock; and how near
 * two pages stand ({@link #shared}).
 */
public final class Kinship {
    /** A part that only a plant of its kind has: its name alone says whose it is. */
    private static final Pattern OF_PLANT = Pattern.compile("(?:stripped_|hollow_|hanging_|flowering_)?(.+)_(?:leaves|log|stem|wood|hyphae|bush|bush_stem|crop)");
    /** A thing that is a plant's only when the plant itself has the rest of the name: {@code fen_moss_carpet}. */
    private static final Pattern OF_ITEM = Pattern.compile("(?:dead_)?(.+)_(?:block|carpet|fan|cap|stem|growth|bush|leaves|plant)");
    /** What a listed item is named by besides its plant: {@code oak} of {@code oak_sapling}. */
    private static final Pattern LISTED = Pattern.compile("(.+)_(?:sapling|seeds?|log|stem|sprout)");

    private Kinship() {}

    /**
     * The plant each unlisted item is a part of, by name within its own mod.
     *
     * @param listed item id to its plant
     * @param items  every item id
     */
    public static <T> Map<String, T> parts(Map<String, T> listed, Collection<String> items) {
        Map<String, T> plants = new HashMap<>();
        Map<String, Boolean> torn = new HashMap<>();
        listed.forEach((id, plant) -> stripped(LISTED, id).ifPresent(name -> {
            T other = plants.putIfAbsent(name, plant);
            if (other != null && !other.equals(plant)) torn.put(name, true);   // two plants by one name: neither's
        }));
        plants.keySet().removeAll(torn.keySet());
        Map<String, T> out = new HashMap<>();
        for (String id : items) {
            if (listed.containsKey(id)) continue;
            stripped(OF_ITEM, id).map(listed::get).or(() -> stripped(OF_PLANT, id).map(plants::get)).ifPresent(plant -> out.put(id, plant));
        }
        return out;
    }

    /**
     * The page each unlisted item is only another look of. A set of looks (a block and all it can be recut as) belongs
     * to a page when that page alone is known among them; an item that two pages so claim is neither's.
     *
     * @param known item id to its page
     * @param sets  the ids in each set of looks
     */
    public static <T> Map<String, T> looks(Map<String, T> known, Collection<? extends Collection<String>> sets) {
        Map<String, T> out = new HashMap<>();
        Set<String> torn = new HashSet<>();
        for (Collection<String> set : sets) {
            Set<T> pages = new HashSet<>();
            for (String id : set) if (known.containsKey(id)) pages.add(known.get(id));
            if (pages.size() != 1) continue;
            T page = pages.iterator().next();
            for (String id : set) {
                if (known.containsKey(id)) continue;
                T other = out.putIfAbsent(id, page);
                if (other != null && !other.equals(page)) torn.add(id);
            }
        }
        out.keySet().removeAll(torn);
        return out;
    }

    /** How many ranks two lineages share from the top. */
    public static int shared(List<String> a, List<String> b) {
        int n = 0;
        while (n < a.size() && n < b.size() && a.get(n).equals(b.get(n))) n++;
        return n;
    }

    private static Optional<String> stripped(Pattern pattern, String id) {
        int colon = id.indexOf(':') + 1;
        Matcher m = pattern.matcher(id.substring(colon));
        return m.matches() ? Optional.of(id.substring(0, colon) + m.group(1)) : Optional.empty();
    }
}

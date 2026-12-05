package com.cybersicilian.exile.rules.bestiary;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Predicate;

/**
 * A creature's place among the others: what it hunts, what hunts it, what it runs from, and how many it keeps company
 * with. Creatures are entity ids; a hunter of people has {@link #PEOPLE} among its prey.
 *
 * @param least the fewest seen together, 0 when that is not known
 * @param most  the most seen together
 */
public record Ecology(Side hunts, Side huntedBy, Side flees, int least, int most) {
    /** The id that stands for you. */
    public static final String PEOPLE = "minecraft:player";
    public static final Ecology NONE = new Ecology(Side.NONE, Side.NONE, Side.NONE, 0, 0);

    /** Some creatures: those that can be named, and how many more there are. */
    public record Side(List<String> known, int others) {
        public static final Side NONE = new Side(List.of(), 0);

        public Side { known = List.copyOf(known); }

        public boolean isEmpty() { return known.isEmpty() && others == 0; }

        static Side of(Collection<String> ids) { return new Side(List.copyOf(ids), 0); }

        private Side seen(Predicate<String> known, Predicate<String> here) {
            List<String> named = this.known.stream().filter(id -> id.equals(PEOPLE) || known.test(id)).toList();
            int rest = (int) this.known.stream().filter(id -> !named.contains(id) && here.test(id)).count();
            return new Side(named, rest);
        }
    }

    public boolean isEmpty() { return hunts.isEmpty() && huntedBy.isEmpty() && flees.isEmpty() && most == 0; }

    /** What a reader sees of it: the creatures they know by name, the rest of those in their world only as a count. */
    public Ecology seen(Predicate<String> known, Predicate<String> here) {
        return new Ecology(hunts.seen(known, here), huntedBy.seen(known, here), flees.seen(known, here), least, most);
    }

    /**
     * Every creature's ecology, from what each hunts, what each runs from, and the least and most of each seen together.
     * What hunts a creature is read back from the hunters; nothing is its own prey.
     */
    public static Map<String, Ecology> web(Map<String, Set<String>> hunts, Map<String, Set<String>> flees, Map<String, int[]> groups) {
        Map<String, Set<String>> hunters = new HashMap<>();
        hunts.forEach((hunter, prey) -> prey.forEach(p -> hunters.computeIfAbsent(p, k -> new TreeSet<>()).add(hunter)));
        Set<String> all = new TreeSet<>(hunts.keySet());
        all.addAll(flees.keySet());
        all.addAll(groups.keySet());
        all.addAll(hunters.keySet());
        Map<String, Ecology> out = new TreeMap<>();
        for (String id : all) {
            int[] group = groups.getOrDefault(id, new int[] {0, 0});
            Ecology e = new Ecology(others(id, hunts), others(id, hunters), others(id, flees), group[0], group[1]);
            if (!e.isEmpty()) out.put(id, e);
        }
        return out;
    }

    private static Side others(String id, Map<String, Set<String>> of) {
        List<String> ids = new ArrayList<>(new TreeSet<>(of.getOrDefault(id, Set.of())));
        ids.remove(id);
        return Side.of(ids);
    }
}

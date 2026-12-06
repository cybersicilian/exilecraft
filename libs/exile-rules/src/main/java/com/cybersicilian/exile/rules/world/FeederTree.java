package com.cybersicilian.exile.rules.world;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.ToDoubleBiFunction;

/**
 * Roads that feed a capital (Ian, 2026-12-03: "Settlements in the same realm should be generally connected to each
 * other, feeding in to the capital of the parent"). Places sit in nested groups, each under a capital: a barony's towns
 * under its seat, a duchy's baronies under the duchy's seat, and so on up. In each group every member but the capital
 * feeds one other member nearer the capital: the one cheapest to reach, counting {@link #LEAN} of how far that one
 * still is from the capital. So neighbours join each other and their road runs on toward the capital, instead of every
 * place laying its own road there, and a place out on its own goes straight to the capital. A group's members are its
 * own places and its parts' capitals, so a part's network joins its parent's at the part's capital, and every place
 * reaches the top capital along a chain of feeds.
 *
 * <p>General: any network that drains to a hub through nested hubs (roads to a seat, carts to a depot, wires to a
 * substation) can use it; the caller says what a place is and how far apart two are (on the overworld, through its
 * {@link SurfaceMetric}). Pure and deterministic: the same groups and distances give the same feeds, in member order.
 */
public final class FeederTree {
    /**
     * How much of the next place's own distance to the capital counts against it: 0 takes the nearest place that is
     * nearer the capital (long sideways chains), 1 sends every place straight to the capital (spokes).
     */
    public static final double LEAN = 0.5;

    private FeederTree() {
    }

    /**
     * A group under a capital: its own places and its parts. The capital is one of its own places or the capital of
     * one of its parts; a place belongs to one group only.
     */
    public record Group<K>(K capital, List<K> places, List<Group<K>> parts) {
        public Group {
            places = List.copyOf(places);
            parts = List.copyOf(parts);
        }

        /** A group of places with no parts. */
        public static <K> Group<K> of(K capital, List<K> places) {
            return new Group<>(capital, places, List.of());
        }

        /** Its own places, then its parts' capitals, each once. */
        public List<K> members() {
            Set<K> m = new LinkedHashSet<>(places);
            for (Group<K> p : parts) m.add(p.capital);
            return List.copyOf(m);
        }
    }

    /** One road: a place and the member it runs to, nearer the group's capital. */
    public record Feed<K>(K from, K to) {
    }

    /** The feeds of every group under each root, roots in order. */
    public static <K extends Comparable<K>> List<Feed<K>> feeds(List<Group<K>> roots, ToDoubleBiFunction<K, K> distance) {
        List<Feed<K>> out = new ArrayList<>();
        Set<K> fed = new HashSet<>();
        for (Group<K> root : roots) collect(root, distance, out, fed);
        return out;
    }

    /** The feeds of one group and every group under it. */
    public static <K extends Comparable<K>> List<Feed<K>> feeds(Group<K> root, ToDoubleBiFunction<K, K> distance) {
        return feeds(List.of(root), distance);
    }

    private static <K extends Comparable<K>> void collect(Group<K> g, ToDoubleBiFunction<K, K> distance,
                                                          List<Feed<K>> out, Set<K> fed) {
        List<K> members = g.members();
        if (!members.contains(g.capital)) {
            throw new IllegalArgumentException("capital " + g.capital + " is neither a place nor a part's capital");
        }
        Map<K, Double> toCapital = new HashMap<>();
        for (K m : members) toCapital.put(m, m.equals(g.capital) ? 0 : distance.applyAsDouble(m, g.capital));
        for (K n : members) {
            if (n.equals(g.capital)) continue;
            if (!fed.add(n)) throw new IllegalArgumentException(n + " feeds in two groups");
            out.add(new Feed<>(n, next(n, members, g.capital, toCapital, distance)));
        }
        for (Group<K> p : g.parts) collect(p, distance, out, fed);
    }

    /** The member {@code n} feeds: the cheapest of those nearer the capital, the capital itself always among them. */
    private static <K extends Comparable<K>> K next(K n, List<K> members, K capital, Map<K, Double> toCapital,
                                                    ToDoubleBiFunction<K, K> distance) {
        double dn = toCapital.get(n);
        K best = capital;
        double bestCost = dn;
        for (K m : members) {
            if (m.equals(n) || m.equals(capital) || !nearer(m, n, toCapital)) continue;
            double cost = distance.applyAsDouble(n, m) + LEAN * toCapital.get(m);
            if (cost < bestCost || (cost == bestCost && m.compareTo(best) < 0)) {
                best = m;
                bestCost = cost;
            }
        }
        return best;
    }

    /** Nearer the capital, ties broken by id, so the feeds of a group never run in a circle. */
    private static <K extends Comparable<K>> boolean nearer(K m, K n, Map<K, Double> toCapital) {
        int c = Double.compare(toCapital.get(m), toCapital.get(n));
        return c < 0 || (c == 0 && m.compareTo(n) < 0);
    }
}

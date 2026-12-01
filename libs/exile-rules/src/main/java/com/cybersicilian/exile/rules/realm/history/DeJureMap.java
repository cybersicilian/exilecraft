package com.cybersicilian.exile.rules.realm.history;

import com.cybersicilian.exile.rules.realm.calc.Dice;
import com.cybersicilian.exile.rules.realm.model.DeJure;
import com.cybersicilian.exile.rules.realm.model.Ids.HoldingId;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.world.Land;

import java.util.*;

/**
 * Draws the fixed de jure map at genesis: lands clump into duchies of 3 to 6 adjoining lands, duchies into kingdoms
 * of 2 to 5 adjoining duchies, by seeded breadth-first growth from the lowest free id. A leftover clump too small to
 * stand joins its neighbour.
 */
final class DeJureMap {
    private static final int STEP = 98;

    private DeJureMap() {
    }

    static DeJure build(List<Land> lands, long seed, int[] next) {
        Map<Integer, List<Integer>> adj = new TreeMap<>();
        for (Land l : lands) adj.put(l.id().v(), l.neighbours().stream().map(LandId::v).sorted().toList());
        List<List<Integer>> duchyLands = clump(adj, 3, 6, seed, 1);
        Map<Integer, Integer> duchyOf = new HashMap<>();
        for (int i = 0; i < duchyLands.size(); i++) for (int l : duchyLands.get(i)) duchyOf.put(l, i);
        Map<Integer, List<Integer>> dadj = new TreeMap<>();
        for (int i = 0; i < duchyLands.size(); i++) {
            Set<Integer> nb = new TreeSet<>();
            for (int l : duchyLands.get(i)) for (int n : adj.get(l)) if (duchyOf.get(n) != i) nb.add(duchyOf.get(n));
            dadj.put(i, List.copyOf(nb));
        }
        List<List<Integer>> kingdomDuchies = clump(dadj, 2, 5, seed, 2);
        SortedMap<HoldingId, List<LandId>> duchies = new TreeMap<>();
        List<HoldingId> ids = new ArrayList<>();
        for (List<Integer> d : duchyLands) {
            HoldingId id = new HoldingId(next[0]++);
            ids.add(id);
            duchies.put(id, d.stream().sorted().map(LandId::new).toList());
        }
        SortedMap<HoldingId, List<HoldingId>> kingdoms = new TreeMap<>();
        for (List<Integer> k : kingdomDuchies) {
            kingdoms.put(new HoldingId(next[0]++), k.stream().sorted().map(ids::get).toList());
        }
        return new DeJure(duchies, kingdoms);
    }

    /** Seeded BFS clumps of size [min, max] over a graph; undersized leftovers merge into a neighbouring clump. */
    private static List<List<Integer>> clump(Map<Integer, List<Integer>> adj, int min, int max, long seed, int salt) {
        Map<Integer, Integer> owner = new HashMap<>();
        List<List<Integer>> out = new ArrayList<>();
        for (int start : adj.keySet()) {
            if (owner.containsKey(start)) continue;
            int target = min + Dice.pick(seed, start, STEP, salt, 0, max - min + 1);
            List<Integer> group = new ArrayList<>();
            ArrayDeque<Integer> q = new ArrayDeque<>(List.of(start));
            while (!q.isEmpty() && group.size() < target) {
                int u = q.poll();
                if (owner.containsKey(u)) continue;
                owner.put(u, out.size());
                group.add(u);
                for (int n : adj.get(u)) if (!owner.containsKey(n)) q.add(n);
            }
            out.add(group);
        }
        for (int i = out.size() - 1; i >= 0; i--) {
            List<Integer> g = out.get(i);
            if (g.size() >= min || out.size() == 1) continue;
            int into = -1;
            for (int u : g) for (int n : adj.get(u)) if (owner.get(n) != i && into < 0) into = owner.get(n);
            if (into < 0) continue;
            out.get(into).addAll(g);
            out.set(i, List.of());
            for (int u : g) owner.put(u, into);
        }
        return out.stream().filter(g -> !g.isEmpty()).toList();
    }
}

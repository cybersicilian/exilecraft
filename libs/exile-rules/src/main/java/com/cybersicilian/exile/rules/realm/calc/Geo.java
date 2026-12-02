package com.cybersicilian.exile.rules.realm.calc;

import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.world.Land;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Hops between lands over the region graph, all pairs, by breadth-first search. */
public final class Geo {
    /** Hops reported between lands that do not connect. */
    public static final int FAR = 99;

    private final Map<Integer, Integer> index = new HashMap<>();
    private final List<Land> lands;
    private final int[][] hops;

    private Geo(List<Land> lands) {
        this.lands = lands;
        for (int i = 0; i < lands.size(); i++) index.put(lands.get(i).id().v(), i);
        int n = lands.size();
        hops = new int[n][n];
        for (int s = 0; s < n; s++) {
            int[] d = hops[s];
            Arrays.fill(d, FAR);
            d[s] = 0;
            ArrayDeque<Integer> q = new ArrayDeque<>();
            q.add(s);
            while (!q.isEmpty()) {
                int u = q.poll();
                for (LandId nb : lands.get(u).neighbours()) {
                    Integer v = index.get(nb.v());
                    if (v != null && d[v] == FAR) {
                        d[v] = d[u] + 1;
                        q.add(v);
                    }
                }
            }
        }
    }

    public static Geo of(List<Land> lands) {
        return new Geo(lands);
    }

    public int hops(LandId a, LandId b) {
        Integer i = index.get(a.v());
        Integer j = index.get(b.v());
        return i == null || j == null ? FAR : hops[i][j];
    }

    public boolean adjacent(LandId a, LandId b) {
        return hops(a, b) == 1;
    }

    public Land land(LandId id) {
        Integer i = index.get(id.v());
        if (i == null) throw new IllegalArgumentException("unknown land " + id.v());
        return lands.get(i);
    }

    public List<Land> lands() {
        return lands;
    }
}

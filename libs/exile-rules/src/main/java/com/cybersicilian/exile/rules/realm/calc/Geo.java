package com.cybersicilian.exile.rules.realm.calc;

import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.world.Land;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Hops between lands over the region graph, all pairs, by breadth-first search: over every link, and over land alone
 * (no sea lane), which is where roads run ({@link #way}).
 */
public final class Geo {
    /** Hops reported between lands that do not connect. */
    public static final int FAR = 99;

    private final Map<Integer, Integer> index = new HashMap<>();
    private final List<Land> lands;
    private final int[][] hops;
    /** Hops over land alone: links that are not sea lanes. */
    private final int[][] roads;

    private Geo(List<Land> lands) {
        this.lands = lands;
        for (int i = 0; i < lands.size(); i++) index.put(lands.get(i).id().v(), i);
        hops = search(false);
        roads = search(true);
    }

    private int[][] search(boolean landOnly) {
        int n = lands.size();
        int[][] out = new int[n][n];
        for (int s = 0; s < n; s++) {
            int[] d = out[s];
            Arrays.fill(d, FAR);
            d[s] = 0;
            ArrayDeque<Integer> q = new ArrayDeque<>();
            q.add(s);
            while (!q.isEmpty()) {
                int u = q.poll();
                for (Land.Link l : lands.get(u).links()) {
                    if (landOnly && l.crossing() == Land.Crossing.SEA) continue;
                    Integer v = index.get(l.to().v());
                    if (v != null && d[v] == FAR) {
                        d[v] = d[u] + 1;
                        q.add(v);
                    }
                }
            }
        }
        return out;
    }

    public static Geo of(List<Land> lands) {
        return new Geo(lands);
    }

    public int hops(LandId a, LandId b) {
        Integer i = index.get(a.v());
        Integer j = index.get(b.v());
        return i == null || j == null ? FAR : hops[i][j];
    }

    /** Hops between lands over land alone, {@link #FAR} when only the sea joins them. */
    public int roadHops(LandId a, LandId b) {
        Integer i = index.get(a.v());
        Integer j = index.get(b.v());
        return i == null || j == null ? FAR : roads[i][j];
    }

    /**
     * The lands a road walks from {@code a} to {@code b} over land, both ends included: each step to the neighbour one
     * hop nearer {@code b} with the lowest id. Empty when only the sea joins them.
     */
    public List<LandId> way(LandId a, LandId b) {
        Integer i = index.get(a.v());
        Integer j = index.get(b.v());
        if (i == null || j == null || roads[i][j] == FAR) return List.of();
        List<LandId> out = new ArrayList<>();
        out.add(a);
        for (int u = i; u != j; ) {
            int next = -1;
            for (Land.Link l : lands.get(u).links()) {
                Integer v = index.get(l.to().v());
                if (l.crossing() == Land.Crossing.SEA || v == null || roads[v][j] != roads[u][j] - 1) continue;
                if (next < 0 || lands.get(v).id().compareTo(lands.get(next).id()) < 0) next = v;
            }
            if (next < 0) return List.of(); // links one way only: no road found
            u = next;
            out.add(lands.get(u).id());
        }
        return out;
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

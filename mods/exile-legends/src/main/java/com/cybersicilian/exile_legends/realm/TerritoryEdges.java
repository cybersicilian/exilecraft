package com.cybersicilian.exile_legends.realm;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** A column owns its west and north edges. Geometry survives changes of government. */
final class TerritoryEdges {
    static final int NORTH = 256, REALM = 512;
    record Edge(int code, String here, String neighbour) {}

    record Run(int start, String region) {}
    record Tile(List<Edge> edges, List<Run> runs) {}

    @FunctionalInterface
    interface RegionAt<T> {
        T key(int x, int z);
    }

    private TerritoryEdges() {}

    /** Sample the actual warped cells, including a one-column halo across chunk seams. */
    static <T> Tile trace(int x0, int z0, RegionAt<T> regions, java.util.function.Function<T, String> id) {
        List<Edge> edges = new ArrayList<>();
        List<Run> runs = new ArrayList<>();
        T previous = null;
        List<T> north = new ArrayList<>(16);
        for (int x = 0; x < 16; x++) north.add(regions.key(x0 + x, z0 - 1));
        for (int z = 0; z < 16; z++) {
            T west = regions.key(x0 - 1, z0 + z);
            for (int x = 0; x < 16; x++) {
                T here = regions.key(x0 + x, z0 + z);
                int i = z * 16 + x;
                if (!here.equals(previous)) runs.add(new Run(i, id.apply(here)));
                previous = here;
                if (!here.equals(west)) edges.add(new Edge(i, id.apply(here), id.apply(west)));
                T above = north.set(x, here);
                if (!here.equals(above)) edges.add(new Edge(i | NORTH, id.apply(here), id.apply(above)));
                west = here;
            }
        }
        return new Tile(List.copyOf(edges), List.copyOf(runs));
    }

    /** Absent houses denote unheld land. With no simulation both sides are unheld. */
    static int[] encode(List<Edge> edges, Map<String, Integer> rulers) {
        int[] codes = new int[edges.size()];
        int i = 0;
        for (Edge edge : edges) {
            boolean shared = Objects.equals(rulers.get(edge.here()), rulers.get(edge.neighbour()));
            codes[i++] = shared ? edge.code() : edge.code() | REALM;
        }
        return codes;
    }
}

package com.cybersicilian.exile.rules.district;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.function.IntBinaryOperator;
import java.util.function.BiFunction;

/** Choose a whole, road-free square in a painted stockpile. The caller checks terrain and other reservations. */
public final class YardPlan {
    private YardPlan() {}

    public record Point(int x, int z) {
        int distance(Point other) { return Math.max(Math.abs(x - other.x), Math.abs(z - other.z)); }
    }

    /**
     * Fit a square to the lowest walking height without filling holes. Only one layer can be
     * cut, up to the caller's budget. The caller still verifies soil, support and permission.
     */
    public static OptionalInt grade(int x, int z, int side, int budget, IntBinaryOperator surface) {
        if (side < 1 || side > Districts.MAX_SIDE || budget < 0) return OptionalInt.empty();
        int low = surface.applyAsInt(x, z), count = 0, cuts = 0;
        for (int i = 0; i < side; i++) for (int j = 0; j < side; j++) {
            int h = surface.applyAsInt(x + i, z + j);
            if (h < low) {
                if (cuts > 0 || (long) low - h > 1) return OptionalInt.empty();
                cuts = count;
                low = h;
            } else if (h > low) {
                if ((long) h - low > 1) return OptionalInt.empty();
                cuts++;
            }
            if (cuts > budget) return OptionalInt.empty();
            count++;
        }
        return OptionalInt.of(low);
    }

    /** Work in priority order, preferring a large unserved district, then a near corner. */
    public static <T> Optional<T> choose(Districts districts, List<Point> served, Point hall, int side, int range,
                                          BiFunction<Integer, Integer, Optional<T>> usable) {
        if (side < 1 || side > Districts.MAX_SIDE || range < 0) return Optional.empty();
        var all = districts.all();
        var roads = all.stream().filter(d -> d.kind == DistrictKind.ROAD).map(d -> d.cells).toList();
        var lots = all.stream().filter(d -> d.kind == DistrictKind.STOCKPILE && !d.paused() && d.cells.size() >= side * side)
                .filter(d -> served.stream().noneMatch(p -> d.cells.contains(p.x, p.z)))
                .sorted(Comparator.comparingInt((Districts.District d) -> d.priority().number)
                        .thenComparingInt(d -> -d.cells.size()).thenComparingInt(d -> d.id))
                .toList();
        for (var lot : lots) {
            List<Point> choices = new ArrayList<>();
            lot.cells.forEach((x, z) -> {
                if (x < hall.x - range || z < hall.z - range || x + side - 1 > hall.x + range
                        || z + side - 1 > hall.z + range || !lot.cells.contains(x + side - 1, z + side - 1)) return;
                choices.add(new Point(x, z));
            });
            choices.sort(Comparator.comparingInt(hall::distance).thenComparingInt(Point::x).thenComparingInt(Point::z));
            for (Point p : choices) {
                if (!covers(lot.cells, roads, p, side)) continue;
                var found = usable.apply(p.x, p.z);
                if (found.isPresent()) return found;
            }
        }
        return Optional.empty();
    }

    /** Shape-only test for plan previews. Terrain, range and reservations still belong to choose. */
    public static boolean hasSquare(Cells cells, List<Cells> roads, int side) {
        if (side < 1 || side > Districts.MAX_SIDE || cells.size() < side*side) return false;
        boolean[] found = {false};
        cells.forEach((x,z) -> {
            if (!found[0] && cells.contains(x + side - 1,z + side - 1))
                found[0] = covers(cells,roads,new Point(x,z),side);
        });
        return found[0];
    }

    private static boolean covers(Cells cells, List<Cells> roads, Point corner, int side) {
        for (int x = corner.x; x < corner.x + side; x++) for (int z = corner.z; z < corner.z + side; z++) {
            if (!cells.contains(x, z)) return false;
            for (var road : roads) if (road.contains(x, z)) return false;
        }
        return true;
    }
}

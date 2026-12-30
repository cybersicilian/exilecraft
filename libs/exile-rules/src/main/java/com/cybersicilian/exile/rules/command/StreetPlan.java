package com.cybersicilian.exile.rules.command;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

/** The brush preview and the town survey use the same centers. Endpoints are lot centers, inclusive. */
public record StreetPlan(int width, int depth, List<Lot> lots, boolean tooLong) {
    public static final int LIMIT = 8;
    /** A path wide enough to walk between the houses, in addition to the footprint itself. */
    public static final int ALLEY = 2;

    public record Lot(int x, int z) {}

    public StreetPlan {
        lots = List.copyOf(lots);
    }

    /** A click makes one lot. A drag snaps to its longer axis. Never silently truncate the order. */
    public static StreetPlan draw(int width, int depth, int turns, Lot start, Lot end) {
        if (width <= 0 || depth <= 0 || turns < 0 || turns > 3) throw new IllegalArgumentException("Invalid building");
        int w = turns % 2 == 0 ? width : depth;
        int d = turns % 2 == 0 ? depth : width;
        long dx = (long) end.x - start.x, dz = (long) end.z - start.z;
        boolean eastWest = Math.abs(dx) >= Math.abs(dz);
        long span = eastWest ? dx : dz;
        long step = (long) (eastWest ? w : d) + ALLEY;
        long count = Math.abs(span) / step + 1;
        List<Lot> lots = new ArrayList<>();
        for (int i = 0; i < Math.min(count, LIMIT); i++) {
            long delta = i * step * Long.signum(span);
            lots.add(new Lot((int) (start.x + (eastWest ? delta : 0)), (int) (start.z + (eastWest ? 0 : delta))));
        }
        return new StreetPlan(w, d, lots, count > LIMIT);
    }

    /** Survey every footprint before handing even the first site to the builders. The query must be read-only. */
    public <T> Optional<List<T>> survey(Function<Lot, Optional<T>> query) {
        if (tooLong || lots.isEmpty() || lots.size() > LIMIT) return Optional.empty();
        List<T> out = new ArrayList<>();
        for (Lot lot : lots) {
            Optional<T> placed = query.apply(lot);
            if (placed.isEmpty()) return Optional.empty();
            out.add(placed.get());
        }
        return Optional.of(List.copyOf(out));
    }
}

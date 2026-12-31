package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile.rules.district.Cells;
import com.cybersicilian.exile.rules.district.DistrictKind;
import java.util.ArrayList;
import java.util.List;

/** Occupied columns and clockwise exterior edges, including islands and the rims of holes. */
record ZoneShape(Cells cells, int[] anchor, List<Side> sides, ZoneMark mark) {
    // In map coordinates z increases downwards. The owned side is to the right of each directed edge.
    record Side(int x, int z, int dx, int dz) {
        boolean faces(Cells other) {
            return other.contains(x + Math.min(0, dx) + Math.min(0, dz),
                    z + Math.min(0, dz) + Math.min(0, -dx));
        }
    }

    static ZoneShape of(Cells cells, DistrictKind kind, int id, List<ZoneShape> earlier) {
        int[] centre = cells.middle(), at = centre.clone();
        var edge = new ArrayList<Side>();
        cells.forEach((x, z) -> {
            if (!cells.contains(x, z - 1)) edge.add(new Side(x, z, 1, 0));
            if (!cells.contains(x + 1, z)) edge.add(new Side(x + 1, z, 0, 1));
            if (!cells.contains(x, z + 1)) edge.add(new Side(x + 1, z + 1, -1, 0));
            if (!cells.contains(x - 1, z)) edge.add(new Side(x, z + 1, 0, -1));
            // The middle of a crescent, ring or pair of islands may belong to another district.
            long d = distance(centre, x, z), best = distance(centre, at[0], at[1]);
            if (!cells.contains(at[0], at[1]) || d < best || d == best && (x < at[0] || x == at[0] && z < at[1])) {
                at[0] = x;
                at[1] = z;
            }
        });
        int used = 0;
        for (var zone : earlier) {
            for (var side : edge) if (side.faces(zone.cells)) {
                used |= 1 << zone.mark.shape();
                break;
            }
        }
        return new ZoneShape(cells, at, List.copyOf(edge), ZoneMark.choose(kind, id, used));
    }

    private static long distance(int[] centre, int x, int z) {
        long dx = (long) centre[0] - x, dz = (long) centre[1] - z;
        return dx * dx + dz * dz;
    }
}

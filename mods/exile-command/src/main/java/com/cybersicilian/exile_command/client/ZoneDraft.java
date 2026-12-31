package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile.rules.district.Cells;
import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile.rules.district.Districts;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Predict only the brush footprint. Signing, live sight and ownership stay with the server. */
record ZoneDraft(ZoneShape included, ZoneShape excluded, long total, int distant, boolean sight, boolean erase,
                 List<Cells> overlaps) {
    interface Area {
        DistrictKind kind();
        Cells cells();
    }

    /** The pointer travels from the high camera. Reach is still measured from the person at the post. */
    static double depth(int reach, double cameraToEye) {
        return Math.max(reach + 16.0, cameraToEye + reach + 2.0);
    }

    static ZoneDraft trace(int x0, int z0, int x1, int z1, DistrictKind kind, boolean erase,
                           boolean sight, Districts.Ground range, List<? extends Area> land) {
        var inside = new Cells();
        var outside = new Cells();
        var same = new LinkedHashSet<Cells>();
        int[] distant = {0};
        Districts.box(x0, z0, x1, z1, (x, z) -> {
            boolean near = range.allows(x, z);
            if (!near) distant[0]++;
            boolean usable = sight && near && eligible(x, z, kind, erase, land, same);
            (usable ? inside : outside).add(x, z);
        });
        long w = Math.abs((long) x0 - x1) + 1, d = Math.abs((long) z0 - z1) + 1;
        return new ZoneDraft(ZoneShape.of(inside, kind, 1, List.of()), ZoneShape.of(outside, kind, 1, List.of()),
                w * d, distant[0], sight, erase, List.copyOf(same));
    }

    private static boolean eligible(int x, int z, DistrictKind kind, boolean erase, List<? extends Area> land,
                                    Set<Cells> same) {
        for (var area : land) {
            if (!area.cells().contains(x, z)) continue;
            if (erase) return true;
            if (area.kind().crosses()) continue;
            if (area.kind() != kind) return false;
            same.add(area.cells());
            return true;
        }
        return !erase;
    }

    int count() { return included.cells().size(); }

    // Touching edges stay independent. A stroke through both interiors keeps the first owner.
    boolean joins() { return overlaps.size() > 1; }

    boolean clipped() { return count() < total; }
    boolean limited() { return (long) count() + excluded.cells().size() < total; }

    void draw(ZoneMesh mesh) {
        mesh.add(recolor(excluded, 0xFFFF8480), false, true, false);
        mesh.hatch(excluded);
        mesh.add(erase ? recolor(included, 0xFFFFB65C) : included, true, false, false);
        mesh.finish();
    }

    private static ZoneShape recolor(ZoneShape s, int c) {
        return new ZoneShape(s.cells(), s.anchor(), s.sides(), new ZoneMark(c, s.mark().shape()));
    }
}

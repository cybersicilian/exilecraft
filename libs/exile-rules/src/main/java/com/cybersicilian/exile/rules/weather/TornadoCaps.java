package com.cybersicilian.exile.rules.weather;

import java.util.Comparator;
import java.util.List;

/**
 * How strong a funnel may grow where it stands. Danger rises with distance from the Foundry at (0, 0), as the rings
 * do: rope tornadoes that strip leaves and fences near the Wake, nothing worse than F2 short of the Hardlands, and the
 * whole Fujita scale only in the Outlands. Each band is "within this many blocks of the centre, at most this scale";
 * past the last band the last one holds. The defaults follow the ring radii in docs/worldgen.md.
 */
public final class TornadoCaps {
    /** Within {@code within} blocks of (0, 0) (straight-line distance, as the rings measure), at most {@code maxF}. */
    public record Band(int within, int maxF) {}

    public static final List<Band> DEFAULT = List.of(
            new Band(1_200, 0), new Band(3_000, 1), new Band(5_400, 2), new Band(7_800, 3), new Band(10_000, 5));

    private TornadoCaps() {}

    /** The highest F scale allowed at (x, z). */
    public static int cap(List<Band> bands, double x, double z) {
        if (bands.isEmpty()) return 5;
        double d = Math.sqrt(x * x + z * z);
        List<Band> sorted = bands.stream().sorted(Comparator.comparingInt(Band::within)).toList();
        for (Band b : sorted) {
            if (d <= b.within()) return b.maxF();
        }
        return sorted.get(sorted.size() - 1).maxF();
    }
}

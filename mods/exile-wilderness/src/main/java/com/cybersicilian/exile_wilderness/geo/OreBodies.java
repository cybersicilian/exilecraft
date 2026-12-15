package com.cybersicilian.exile_wilderness.geo;

import com.cybersicilian.exile.rules.realm.world.Feature;
import com.cybersicilian.exile_wilderness.world.OrePlan;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * A region's planned features at seed time (#1674): the spots the ore plan tries each rich deposit at ({@link OrePlan},
 * the same spots {@code exile_wilderness:ore_plan} gives the deposit features), kept where the deposit's own holds
 * pass. Each is a {@link Feature.Kind#ORE} feature whose tag is the ore's name, so the history can seat a people on it
 * and the deposit in game stands where the feature says. The same plan places the landforms the history reads as cave
 * mouths and volcanic ground (a sinkhole, a sea cave, a cinder cone), each a feature of its own kind tagged with the
 * landform. The ore's depths and the ground's last say (too steep, under water) are the chunk's to decide, so a body
 * listed here can still fail to form in the odd chunk; the ring, the rock, the biome and the region are checked here.
 */
public final class OreBodies {
    private OreBodies() {}

    /**
     * One planned feature: what the history reads it as, its name in the plan (an ore, a landform), its
     * one-chunk-in-{@code chance} odds, and whether it is thinned on the ball ({@link OrePlan#at}).
     */
    public record Deposit(Feature.Kind kind, String ore, int chance, boolean globe) {
        /** A rich deposit of the ore table. */
        public Deposit(String ore, int chance) {
            this(Feature.Kind.ORE, ore, chance, false);
        }
    }

    /** Whether a planned feature may form at a block: in the region, in its ring, in one of its rocks, in its biome. */
    @FunctionalInterface
    public interface Holds {
        boolean test(String ore, int x, int z);
    }

    /** As {@link #in(long, List, RegionOutline, Holds, int, double)} on a flat map: nothing is thinned. */
    public static List<Feature> in(long seed, List<Deposit> table, RegionOutline outline, Holds holds, int most) {
        return in(seed, table, outline, holds, most, 0);
    }

    /**
     * The region's planned features: for each row in table order, its planned spots inside the outline's bounds that
     * {@code holds} passes, nearest the region's middle first, at most {@code most} of each.
     *
     * @param sphereRadius the radius of the ball the map draws, for the rows thinned on it; 0 on a flat map
     */
    public static List<Feature> in(long seed, List<Deposit> table, RegionOutline outline, Holds holds, int most,
                                   double sphereRadius) {
        List<Feature> out = new ArrayList<>();
        if (outline.points().isEmpty()) return out;
        int x0 = Integer.MAX_VALUE, z0 = Integer.MAX_VALUE, x1 = Integer.MIN_VALUE, z1 = Integer.MIN_VALUE;
        long sx = 0, sz = 0;
        for (RegionOutline.Point p : outline.points()) {
            x0 = Math.min(x0, p.x());
            z0 = Math.min(z0, p.z());
            x1 = Math.max(x1, p.x());
            z1 = Math.max(z1, p.z());
            sx += p.x();
            sz += p.z();
        }
        int pad = Math.max(1, outline.pitch());
        long mx = sx / outline.points().size(), mz = sz / outline.points().size();
        Comparator<OrePlan.Spot> nearest = Comparator
                .comparingLong((OrePlan.Spot s) -> (s.x() - mx) * (s.x() - mx) + (s.z() - mz) * (s.z() - mz))
                .thenComparingInt(OrePlan.Spot::x).thenComparingInt(OrePlan.Spot::z);
        for (Deposit d : table) {
            List<OrePlan.Spot> spots = new ArrayList<>(OrePlan.within(seed, d.ore(), d.chance(),
                    d.globe() ? sphereRadius : 0, x0 - pad, z0 - pad, x1 + pad, z1 + pad));
            spots.removeIf(s -> !holds.test(d.ore(), s.x(), s.z()));
            spots.sort(nearest);
            String tag = d.ore();
            for (int i = 0; i < spots.size() && i < most; i++) {
                out.add(new Feature(d.kind(), "", tag, spots.get(i).x(), spots.get(i).z()));
            }
        }
        return out;
    }

    /** The planned features as a source for {@link RegionFeatures}. */
    public static SeedSource source(long seed, List<Deposit> table, Holds holds, int most, double sphereRadius) {
        List<Deposit> rows = List.copyOf(table);
        return outline -> in(seed, rows, outline, holds, most, sphereRadius);
    }
}

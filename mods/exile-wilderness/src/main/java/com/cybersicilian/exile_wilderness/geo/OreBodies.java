package com.cybersicilian.exile_wilderness.geo;

import com.cybersicilian.exile.rules.realm.world.Feature;
import com.cybersicilian.exile_wilderness.world.OrePlan;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * A region's ore bodies at seed time (#1674): the spots the ore plan tries each rich deposit at ({@link OrePlan}, the
 * same spots {@code exile_wilderness:ore_plan} gives the deposit features), kept where the deposit's own holds pass.
 * Each is a {@link Feature.Kind#ORE} feature whose tag is the ore's name, so the history can seat a people on it and
 * the deposit in game stands where the feature says. The biome hold and the ore's depths are the chunk's to decide, so
 * a body listed here can still fail to form in the odd chunk; the ring, the rock and the region are checked here.
 */
public final class OreBodies {
    private OreBodies() {}

    /** One rich deposit of the ore table: its name and its one-chunk-in-{@code chance} odds. */
    public record Deposit(String ore, int chance) {
    }

    /** Whether a deposit of the ore may form at a block: in the region, in the deposit's ring, in one of its rocks. */
    @FunctionalInterface
    public interface Holds {
        boolean test(String ore, int x, int z);
    }

    /**
     * The region's ore bodies: for each deposit in table order, its planned spots inside the outline's bounds that
     * {@code holds} passes, nearest the region's middle first, at most {@code most} of each ore.
     */
    public static List<Feature> in(long seed, List<Deposit> table, RegionOutline outline, Holds holds, int most) {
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
            List<OrePlan.Spot> spots = new ArrayList<>(OrePlan.within(seed, d.ore(), d.chance(), x0 - pad, z0 - pad, x1 + pad, z1 + pad));
            spots.removeIf(s -> !holds.test(d.ore(), s.x(), s.z()));
            spots.sort(nearest);
            for (int i = 0; i < spots.size() && i < most; i++) {
                out.add(new Feature(Feature.Kind.ORE, "", d.ore(), spots.get(i).x(), spots.get(i).z()));
            }
        }
        return out;
    }
}

package com.cybersicilian.exile_wilderness.geo;

import com.cybersicilian.exile_wilderness.geo.RegionKind.Sample;
import com.cybersicilian.exile_wilderness.geo.Terrain.Ground;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * A region's land, measured from its probes for the gazetteer: its rough area, the span of its land's height, and
 * what share of it each kind of ground covers, largest first. Pure, so any reader of regions (the atlas's entry, a
 * command, a realm's wealth rule) can use it.
 *
 * @param area   square blocks, from the probe count times the probe spacing squared
 * @param low    lowest land height, or the sea level when the region is all water
 * @param high   highest land height, likewise
 * @param ground each ground's share in whole percent, largest first, omitting those under one percent
 */
public record RegionSurvey(long area, int low, int high, List<Share> ground) {
    /** One kind of ground and its share of the region, in whole percent. */
    public record Share(Ground ground, int percent) {
    }

    public static RegionSurvey of(List<Sample> samples, int seaLevel) {
        if (samples.isEmpty()) {
            return new RegionSurvey(0, seaLevel, seaLevel, List.of());
        }
        double step = spacing(samples);
        Map<Ground, Integer> count = new EnumMap<>(Ground.class);
        int lo = Integer.MAX_VALUE;
        int hi = Integer.MIN_VALUE;
        for (Sample s : samples) {
            count.merge(s.ground(), 1, Integer::sum);
            if (!s.ground().water()) {
                lo = Math.min(lo, s.height());
                hi = Math.max(hi, s.height());
            }
        }
        List<Share> shares = new ArrayList<>();
        count.forEach((g, n) -> {
            int pct = (int) Math.round(100.0 * n / samples.size());
            if (pct >= 1) {
                shares.add(new Share(g, pct));
            }
        });
        shares.sort(Comparator.comparingInt(Share::percent).reversed().thenComparing(Share::ground));
        return new RegionSurvey(Math.round(samples.size() * step * step),
                lo == Integer.MAX_VALUE ? seaLevel : lo, hi == Integer.MIN_VALUE ? seaLevel : hi, List.copyOf(shares));
    }

    /** The probe grid's spacing: the smallest gap between two distinct probe columns (probes sit on a grid). */
    static double spacing(List<Sample> samples) {
        int[] xs = samples.stream().mapToInt(Sample::x).distinct().sorted().toArray();
        int[] zs = samples.stream().mapToInt(Sample::z).distinct().sorted().toArray();
        int best = Integer.MAX_VALUE;
        for (int i = 1; i < xs.length; i++) {
            best = Math.min(best, xs[i] - xs[i - 1]);
        }
        for (int i = 1; i < zs.length; i++) {
            best = Math.min(best, zs[i] - zs[i - 1]);
        }
        return best == Integer.MAX_VALUE ? 0 : best;
    }
}

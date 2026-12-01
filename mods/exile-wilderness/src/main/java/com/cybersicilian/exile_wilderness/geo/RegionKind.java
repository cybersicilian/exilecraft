package com.cybersicilian.exile_wilderness.geo;

import com.cybersicilian.exile_wilderness.geo.Terrain.Ground;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * What a region is, read off its terrain: a sea (or, by its shape, a bay, a strait or the open deeps: SeaShape), a
 * coast, a mountain range, fells (high rough ground), snowfields, barrens, marsh, a river vale, a forest tract, or open
 * downs. The id is the voice form a region's name uses; "on" is the word a landmark title uses for standing there
 * ("The Observatory on the Greywether Fells").
 */
public enum RegionKind {
    /** Water among land, open on several sides: "the Marl Sea", "Rush Water". */
    SEA("sea", "on", "Sea"),
    /** Water held by land on most sides, open one way: "Kettle Bay", "the Gulf of Oris". */
    BAY("bay", "on", "Bay"),
    /** A narrow water between two shores, open at both ends: "the Wether Sound", "Fretum Corant". */
    STRAIT("strait", "on", "Strait"),
    /** Open water with no land in reach: "the Crow Deeps", "Oceanus Velix". */
    DEEPS("deeps", "on", "Open sea"),
    COAST("coast", "on", "Coast"),
    RANGE("range", "in", "Mountains"),
    FELLS("fells", "on", "Fells"),
    SNOWFIELD("snowfield", "in", "Snowfield"),
    WASTE("waste", "in", "Barrens"),
    MARSH("marsh", "in", "Marsh"),
    VALE("vale", "in", "Vale"),
    WOOD("wood", "in", "Forest"),
    DOWNS("downs", "on", "Downs");

    public final String id;
    public final String on;
    public final String label;

    RegionKind(String id, String on, String label) {
        this.id = id;
        this.on = on;
        this.label = label;
    }

    /** Whether a region of this kind is open water (a sea of some shape). */
    public boolean water() {
        return this == SEA || this == BAY || this == STRAIT || this == DEEPS;
    }

    /** Whether a region of this kind is high enough to name its highest point. */
    public boolean high() {
        return this == RANGE || this == FELLS;
    }

    /**
     * The kind from a region's samples (a sea comes out as SEA; its shape is read after, by SeaShape). Order matters:
     * water first (a sea or a coast is what you see), then height
     * (a range or fells), then the climate's ground (snow, dry, marsh), then rivers (a vale), then cover.
     */
    public static RegionKind classify(List<Sample> samples, int seaLevel) {
        if (samples.isEmpty()) {
            return DOWNS;
        }
        Map<Ground, Integer> count = new EnumMap<>(Ground.class);
        int landN = 0;
        long landSum = 0;
        int lo = Integer.MAX_VALUE;
        int hi = Integer.MIN_VALUE;
        for (Sample s : samples) {
            count.merge(s.ground(), 1, Integer::sum);
            if (!s.ground().water()) {
                landN++;
                landSum += s.height();
                lo = Math.min(lo, s.height());
                hi = Math.max(hi, s.height());
            }
        }
        double n = samples.size();
        double ocean = count.getOrDefault(Ground.OCEAN, 0) / n;
        double shore = count.getOrDefault(Ground.SHORE, 0) / n;
        if (ocean >= 0.6) {
            return SEA;
        }
        if (ocean + shore >= 0.2 && landN / n >= 0.3) {
            return COAST;
        }
        double mean = landN == 0 ? seaLevel : landSum / (double) landN;
        int relief = landN == 0 ? 0 : hi - lo;
        if (count.getOrDefault(Ground.PEAK, 0) / n >= 0.35 || mean >= seaLevel + 100) {
            return RANGE;
        }
        if (count.getOrDefault(Ground.SNOW, 0) / n >= 0.4) {
            return SNOWFIELD;
        }
        if (count.getOrDefault(Ground.DRY, 0) / n >= 0.4) {
            return WASTE;
        }
        if (count.getOrDefault(Ground.MARSH, 0) / n >= 0.3) {
            return MARSH;
        }
        if (mean >= seaLevel + 45 || relief >= 60) {
            return FELLS;
        }
        if (count.getOrDefault(Ground.RIVER, 0) / n >= 0.06) {
            return VALE;
        }
        if (count.getOrDefault(Ground.WOOD, 0) / n >= 0.45) {
            return WOOD;
        }
        return DOWNS;
    }

    /** One probe of a region: where, how high, and what ground. */
    public record Sample(int x, int z, int height, Ground ground) {
    }
}

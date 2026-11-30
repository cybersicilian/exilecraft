package com.cybersicilian.exile.rules;

/**
 * The world's clocks, slowed for a casual pace (Ian, 29 Nov 2026: "spread out … a more casual pace"). Pure rule, no
 * Minecraft. Each factor scales one clock against vanilla, so a farm's rhythm stretches over more sessions and the
 * body asks less of you while it does:
 * <ul>
 *   <li>{@code cropGrowth}: the share of vanilla's growth ticks a crop keeps (1/3 is three times slower). It
 *       multiplies whatever other rules leave a crop (a parched field's share, {@link Irrigation#growth}), so the
 *       world rolls once per tick, not once per rule.</li>
 *   <li>{@code calorieBurn}: the share of the resting and exertion burn that time costs you. Work that costs calories
 *       by the act (felling a tree) is not a clock and keeps its price.</li>
 *   <li>{@code shelfLife}: how many times longer food keeps. It multiplies the shelf, so preserving still multiplies
 *       on top and a crop lasts as many harvests as it did before.</li>
 * </ul>
 * Trees grow in Dynamic Trees and seasons turn in Serene Seasons; their factors live in those mods' configs, set to
 * the same pace (docs/pacing.md).
 */
public record Pace(double cropGrowth, double calorieBurn, double shelfLife) {
    /** Vanilla's clocks. */
    public static final Pace VANILLA = new Pace(1, 1, 1);
    /** The pack's pace: crops three times slower, calories burned at half the rate, food keeping three times longer. */
    public static final Pace DEFAULTS = new Pace(1.0 / 3.0, 0.5, 3.0);

    public Pace {
        cropGrowth = clamp01(cropGrowth);
        calorieBurn = Math.max(0, calorieBurn);
        shelfLife = shelfLife > 0 ? shelfLife : 1;
    }

    /** The share of vanilla's growth a crop keeps, given the share {@code others} that other rules leave it. */
    public double growth(double others) { return cropGrowth * clamp01(others); }

    /**
     * Whether a growth vanilla would allow is held back. {@code roll} is uniform in [0, 1); the crop keeps the
     * growth only when the roll falls under {@link #growth}, so it grows at that share of its speed.
     */
    public boolean holdsBack(double others, double roll) { return roll >= growth(others); }

    /** Calories a clock burn of {@code perSecond} really costs per second. */
    public double burn(double perSecond) { return perSecond * calorieBurn; }

    /** A food's shelf at this pace. */
    public Spoilage.Shelf shelf(Spoilage.Shelf base) { return base.times(shelfLife); }

    private static double clamp01(double v) { return Double.isNaN(v) ? 1 : Math.max(0, Math.min(1, v)); }
}

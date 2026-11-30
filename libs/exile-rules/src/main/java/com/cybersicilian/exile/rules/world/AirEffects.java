package com.cybersicilian.exile.rules.world;

/**
 * What air pollution does, as two curves over the air level (design bible: "Air pollution slows crops and lowers
 * village mood"). Pressure is 0 at or below {@code clean} and 1 at or above {@code heavy}, linear between; Commons
 * reads it for mood, and later raids and lung sickness read it too. Crop growth falls linearly from 1 to
 * {@code minCropGrowth} as pressure rises.
 *
 * @param clean         air level at or below which nothing happens
 * @param heavy         air level at or above which pollution is at full pressure
 * @param minCropGrowth the growth multiplier at full pressure (0..1)
 */
public record AirEffects(double clean, double heavy, double minCropGrowth) {
    public AirEffects {
        clean = Math.max(0, clean);
        heavy = Math.max(clean, heavy);
        minCropGrowth = Math.max(0, Math.min(1, minCropGrowth));
    }

    /** 0 (clean air) to 1 (heavy). */
    public double pressure(double air) {
        if (air <= clean) return 0;
        if (air >= heavy) return 1;
        return (air - clean) / (heavy - clean);
    }

    /** The share of normal crop growth that happens in this air (1 clean, {@code minCropGrowth} when heavy). */
    public double cropGrowth(double air) { return 1.0 - (1.0 - minCropGrowth) * pressure(air); }
}

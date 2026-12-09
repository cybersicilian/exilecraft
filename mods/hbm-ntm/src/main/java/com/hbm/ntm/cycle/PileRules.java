package com.hbm.ntm.cycle;

/**
 * The Chicago Pile's rules (upstream {@code pile/}: {@code TileEntityPileFuel}, {@code TileEntityPileSource},
 * {@code BlockGraphiteRod}; plan § 2, keep row 7), stepped once a second. Neutrons go out of a channel along the six
 * axes, up to {@value #RANGE} blocks through graphite; a ray must cross at least one graphite block to be slowed enough
 * to count, stops at the first fuel channel it reaches, and stops at an inserted control rod. A source sends
 * {@value #SOURCE_EMIT} down each axis; a fuel channel sends on {@value #FUEL_GAIN} of what it took in down each axis,
 * so a fuel channel seeing four others is critical and one seeing more runs away. Flux heats the fuel and, past
 * {@value #BREED_DOSE} taken in, turns its natural uranium into irradiated uranium that carries plutonium: breeding with
 * no power, no enrichment and no reprocessing plant. NTM's breeding reactor merges into this (same verb, same act).
 */
public final class PileRules {
    /** Blocks a ray goes out. */
    public static final int RANGE = 5;
    /** Graphite a ray must cross before it counts (slow neutrons). */
    public static final int MODERATION = 1;
    /** A source's flux down each axis, each second. */
    public static final double SOURCE_EMIT = 10;
    /** Of what a fuel channel takes in, the share it sends down each axis. */
    public static final double FUEL_GAIN = 0.25;
    /** Heat per unit of flux taken in. */
    public static final double HEAT_PER_FLUX = 0.05;
    /** Share of the heat over ambient a channel loses each second to the graphite around it. */
    public static final double COOLING = 0.02;
    /** The fuel melts at this heat (°C): the channel slumps to debris and spills into the land. */
    public static final double MELT = 1200;
    /** A hand may lift a slug out below this heat. */
    public static final double HAND_SAFE = 200;
    /** Flux a natural-uranium slug takes in before it is irradiated: five minutes beside one source. */
    public static final double BREED_DOSE = 3000;
    /** Land contamination (SPILL) a melted channel writes. */
    public static final double MELT_SPILL = 30;
    public static final double AMBIENT = 20;

    private PileRules() {}

    /** Heat after one second at {@code heat} taking in {@code flux}. */
    public static double heat(double heat, double flux) {
        return AMBIENT + (heat - AMBIENT) * (1 - COOLING) + flux * HEAT_PER_FLUX;
    }

    /** What a fuel channel that took in {@code flux} sends down each axis. */
    public static double fuelEmit(double flux) { return flux * FUEL_GAIN; }
}

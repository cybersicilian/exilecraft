package com.cybersicilian.exile.rules.units;

/**
 * Laser power, the third grid (docs/progression/design-calls-laser-power.md, #1104). The Enderic Laser turns FE into a
 * beam; a beam powers only laser blocks ({@code #oritech:laser_powered}), bends off Laser Mirrors, and a Laser Receiver
 * turns it back into FE at a loss. Blocks with no energy store of their own (AE2's quantum link, the Stellar Cannon)
 * keep a beam charge that the beam fills and their work drains.
 *
 * <p>The Oritech fork keeps its own copy of {@link #RECEIVER_PERCENT} and {@link #MAX_MIRROR_HOPS} in its config so it
 * still builds alone (as with {@code Shell.Role}); keep the two in step. These are balance numbers to tune in play.
 */
public final class LaserPower {
    private LaserPower() {}

    /** Share of the wire input sent as optical work by a stock arm. */
    public static final int EMITTER_PERCENT = 80;

    /** Price a useful pulse once. Zero declines invalid or unrepresentable arm debits. */
    public static int pulseCost(int beamFe) {
        if (beamFe <= 0) return 0;
        long input = Math.ceilDiv(100L * beamFe, EMITTER_PERCENT);
        return input > Integer.MAX_VALUE ? 0 : (int) input;
    }

    /** Share of a beam's FE a Laser Receiver puts back onto wires. */
    public static final int RECEIVER_PERCENT = 75;
    /** Mirrors one beam may bounce off before it scatters. */
    public static final int MAX_MIRROR_HOPS = 8;
    /** FE per AE (Applied Energistics 2's own rate). */
    public static final int FE_PER_AE = 2;
    /** A quantum link chamber's draw while linked: AE2's 22 AE/t idle draw, paid from the beam instead of the grid. */
    public static final int QUANTUM_LINK_FE_PER_TICK = 22 * FE_PER_AE;
    /** Ticks of work a beam charge holds, so a beam that blinks (a mob crossing it) doesn't drop the link. */
    public static final int CHARGE_BUFFER_TICKS = 100;
    /** AE2's {@code spatialPowerMultiplier} (its default, which the pack keeps): AE per block of a spatial region. */
    public static final int AE2_SPATIAL_AE_PER_BLOCK = 1250;
    /** The largest spatial span: AE2's 128-block cell, whose pylon faces stand 129 apart. */
    public static final int LARGEST_SPATIAL_SPAN = 129;
    /** AE2's cost of the largest transfer at full pylon efficiency: 129³ × 1250 = 2,683,361,250 AE. */
    public static final double LARGEST_SPATIAL_AE =
            (double) LARGEST_SPATIAL_SPAN * LARGEST_SPATIAL_SPAN * LARGEST_SPATIAL_SPAN * AE2_SPATIAL_AE_PER_BLOCK;
    /** FE one fully fed Enderic Laser puts out per tick (Oritech's {@code laserArmConfig.maxEnergyInsertion}). */
    public static final int LASER_FE_PER_TICK = 1_024;
    /**
     * A spatial IO port's beam charge, which is also what the largest transfer costs: one in-game day (24,000 ticks)
     * of one fully fed laser, 24,576,000 FE. Design call (#1104, "don't block on balance"): the beam pays spatial
     * transfers at its own exchange rate, not AE2's 2 FE/AE, because the largest transfer at that rate (5.37 billion FE)
     * would take one laser about 60 in-game days. Smaller transfers scale down linearly with AE2's own cost
     * ({@link #spatialBeamFe}); a thinner pylon frame raises AE2's cost, so it can pass the charge: build the pylons out.
     */
    public static final long SPATIAL_CHARGE_FE = 24_000L * LASER_FE_PER_TICK;
    /** FE one stock Enderic Laser (no addons) puts into its beam each tick: Oritech's {@code energyPerTick}, 256 kW. */
    public static final int STOCK_LASER_FE_PER_TICK = 128;
    /**
     * FE a beam spends on one item it cuts, engraves or blasts in passing (design-calls-power-tiers call 3, #1345):
     * 500 kJ, a furnace's share of a lump of coal. One stock laser does an item about every 2 s, slower than a fan on
     * purpose: the fan keeps bulk cooking, the beam keeps precision and range.
     */
    public static final long BEAM_WORK_FE = 5_000;

    /** FE a receiver gives for {@code beamFe} of beam. Rounds down: the loss is never zero. */
    public static long received(long beamFe) {
        if (beamFe <= 0) return 0;
        return beamFe / 100 * RECEIVER_PERCENT + beamFe % 100 * RECEIVER_PERCENT / 100;
    }

    /** FE a beam charge takes: as much as was sent, up to the room left. */
    public static long accept(long charge, long incoming, long capacity) {
        if (charge < 0 || charge >= capacity || incoming <= 0) return 0;
        return Math.min(incoming, capacity - charge);
    }

    /** The beam charge a block that draws {@code fePerTick} keeps. */
    public static long buffer(long fePerTick) {
        return fePerTick > Long.MAX_VALUE / CHARGE_BUFFER_TICKS
                ? Long.MAX_VALUE : Math.max(0, fePerTick) * CHARGE_BUFFER_TICKS;
    }

    /** {@code aeCost} in FE at AE2's own rate. Not what a beam pays for a spatial transfer: see {@link #spatialBeamFe}. */
    public static long spatialFe(double aeCost) {
        return (long) Math.ceil(Math.max(0, aeCost) * FE_PER_AE);
    }

    /** FE a spatial IO transfer that would cost AE2 {@code aeCost} takes from the beam charge (the beam exchange rate). */
    public static long spatialBeamFe(double aeCost) {
        return (long) Math.ceil(Math.max(0, aeCost) * SPATIAL_CHARGE_FE / LARGEST_SPATIAL_AE);
    }

    /** Ticks a beam of {@code fePerTick} takes over one item of beam work; -1 when it carries nothing. */
    public static long beamWorkTicks(long fePerTick) {
        if (fePerTick <= 0) return -1;
        return Math.ceilDiv(BEAM_WORK_FE, fePerTick);
    }
}

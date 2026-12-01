package com.cybersicilian.exile.rules.units;

/**
 * Resonance into power, the one way it goes (docs/progression/magic-industry.md, seam 2; #558). The Resonance Coil
 * (Act 7) burns Liquid Resonance into FE at a fixed rate. Nothing turns FE back into Resonance, so a grid can never
 * make mana. These are balance numbers to tune in play: per hour of work, a garden or an altar feeding a coil should
 * power less than the same work spent on diesel.
 */
public final class ResonancePower {
    private ResonancePower() {}

    /** FE made from each mB (each R) burned. */
    public static final int FE_PER_MB = 50;
    /** The most Resonance one coil burns in a tick, so one coil makes at most {@code FE_PER_MB * MAX_MB_PER_TICK} FE/t. */
    public static final int MAX_MB_PER_TICK = 2;
    /** Liquid Resonance a coil holds. */
    public static final int TANK_MB = 4_000;
    /** FE a coil holds before it stops burning. */
    public static final int BUFFER_FE = 10_000;

    /**
     * mB a coil burns this tick: as much as it has, up to {@link #MAX_MB_PER_TICK}, and only as much as its FE buffer
     * has room for whole. A full buffer burns nothing, so Resonance is never wasted.
     */
    public static int burn(int tankMb, int energy, int capacity) {
        return burn(tankMb, energy, capacity, FE_PER_MB);
    }

    /** {@link #burn(int, int, int)} for a coil making {@code fePerMb} from each mB ({@link #fePerMb}). */
    public static int burn(int tankMb, int energy, int capacity, int fePerMb) {
        int room = Math.max(0, capacity - energy) / Math.max(1, fePerMb);
        return Math.max(0, Math.min(MAX_MB_PER_TICK, Math.min(tankMb, room)));
    }

    /** FE that {@code mb} of Resonance makes. */
    public static int fe(int mb) {
        return fe(mb, FE_PER_MB);
    }

    public static int fe(int mb, int fePerMb) {
        return Math.max(0, mb) * Math.max(0, fePerMb);
    }

    /**
     * FE each mB makes in a coil whose builder's Arcana draws {@code output} more from it ({@code arcana.resonance_output},
     * #1266): 50 at 0, 65 at Arcana 99's 0.3. The tick limit stays, so a coil burns no faster, it only gives more.
     */
    public static int fePerMb(double output) {
        return (int) Math.round(FE_PER_MB * (1 + Math.max(0, output)));
    }
}

package com.cybersicilian.exile_wilderness.world.island;

/**
 * How far a malignance reaches from its source (docs/places/fortress-of-solitude.md, "The malignance"): pure maths, no
 * world ({@code TaintTest}). Whole within {@code core} blocks of the source, then thinning evenly to nothing at
 * {@code reach}; past the reach nothing is touched, which is the bound on how far it can ever spread.
 *
 * @param x     the source's block x
 * @param z     the source's block z
 * @param core  blocks from the source within which every column is taken
 * @param reach blocks from the source past which none is
 */
public record Taint(int x, int z, int core, int reach) {
    public Taint {
        core = Math.max(0, core);
        reach = Math.max(core + 1, reach);
    }

    /** The malignance's strength at a world column: 1 within the core, 0 from the reach outward. */
    public double strength(int wx, int wz) {
        double d = Math.hypot(wx - x, wz - z);
        return d <= core ? 1 : d >= reach ? 0 : 1 - (d - core) / (reach - core);
    }

    /**
     * Whether a column is taken, given its blot: a value in [0, 1) that is smooth over a few blocks, so the taken
     * ground lies in blotches whose share of the ground is the strength there. Every column is taken at full
     * strength and none at zero.
     */
    public boolean takes(int wx, int wz, double blot) {
        double s = strength(wx, wz);
        return s > 0 && blot < s * 1.05;
    }

    /** How many blocks of rock under the soil the malignance has seeped into at a column: 1 to 6, deeper nearer. */
    public int seep(int wx, int wz) {
        return 1 + (int) Math.round(5 * strength(wx, wz));
    }

    /** Whether the island whose centre is this column is the malignance's by half or more: it takes its sky too. */
    public boolean rules(int wx, int wz) {
        return strength(wx, wz) >= 0.5;
    }
}

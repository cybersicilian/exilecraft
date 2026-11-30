package com.jamming_dino.jd_resource_nodes.strain;

/**
 * The fork's one rule: a node's throughput depletes with mining, and power takes the strain back off.
 * Pure Java with no Minecraft types, so it is tested with JUnit. Friendsgiving fork (FORK.md, change 1).
 *
 * <ul>
 *   <li>Each harvest adds one strain. A node's reserve (harvests before it is spent) is set by its purity.</li>
 *   <li>The refill after a harvest takes {@code base x (1 + strain / reserve x stretch)}, with the strain the node
 *       carried when it was mined, so a fresh node refills at the base time and a strained one ever slower.</li>
 *   <li>At strain at or above the reserve the node is spent: it stays its base block and never refills (rule 5,
 *       finite early).</li>
 *   <li>Relief takes strain off, whatever delivers it ({@link #relieve}). A spent node revives once strain falls
 *       below its reserve. The node pressurizer (Act 7) is the first road: it turns FE into relief
 *       ({@link #reliefFromPower}), one harvest's strain per base refill time at its rated draw, which is exactly what
 *       a node mined as fast as it refills adds, so a powered node holds steady at its base rate.</li>
 * </ul>
 */
public final class NodeStrain {
    private final StrainRules rules;

    public NodeStrain(StrainRules rules) {
        this.rules = rules;
    }

    public StrainRules rules() {
        return rules;
    }

    /** Harvests the node gives, from fresh, before it is spent. */
    public int reserve(Purity purity) {
        return rules.reserve(purity);
    }

    /** Items one harvest yields. */
    public int yield(Purity purity) {
        return rules.yield(purity);
    }

    /** Strain after one more harvest. */
    public double afterHarvest(double strain) {
        return Math.max(0, strain) + 1;
    }

    /** A spent node stays its base block and never refills until strain falls below its reserve. */
    public boolean isSpent(double strain, Purity purity) {
        return strain >= rules.reserve(purity);
    }

    /** Harvests left before the node is spent (0 when spent). */
    public int harvestsLeft(double strain, Purity purity) {
        return (int) Math.max(0, Math.ceil(rules.reserve(purity) - Math.max(0, strain)));
    }

    /**
     * Ticks a node takes to refill after a harvest, given the strain it carried when it was mined.
     * {@code base x (1 + strain / reserve x stretch)}, rounded up, at least 1. Strain past the reserve counts as the
     * reserve (a spent node does not refill at all; see {@link #isSpent}).
     */
    public int refillTicks(int baseTicks, double strainBeforeHarvest, Purity purity) {
        int base = Math.max(1, baseTicks);
        int reserve = rules.reserve(purity);
        double load = Math.min(Math.max(0, strainBeforeHarvest), reserve) / reserve;
        double ticks = base * (1 + load * rules.stretch());
        return (int) Math.max(1, Math.ceil(ticks - 1e-9));
    }

    /**
     * Strain taken off by relief from any source: power, a ritual, a fertilizer, a contraption (Ian, 2026-11-30:
     * "solutions to problems shouldn't be specific, but allow creativity"). Relief is in harvests of strain; the
     * result is never below zero, and negative relief does nothing.
     */
    public double relieve(double strain, double relief) {
        return Math.max(0, Math.max(0, strain) - Math.max(0, relief));
    }

    /**
     * The node pressurizer's road: relief one tick of {@code energyFe} buys. One harvest per base refill time at the
     * rated draw, in proportion below it, and no more above it.
     */
    public double reliefFromPower(long energyFe, int baseTicks) {
        if (energyFe <= 0) {
            return 0;
        }
        double share = Math.min(1.0, (double) energyFe / rules.ratedDrawFe());
        return share / Math.max(1, baseTicks);
    }

    /** FE a pressurizer should spend this tick on a node: none when it carries no strain, else its rated draw. */
    public int drawFor(double strain) {
        return strain > 0 ? rules.ratedDrawFe() : 0;
    }
}

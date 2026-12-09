package com.hbm.ntm.rbmk.sim;

/**
 * What the pack's upgrades do to one reactor (plan § 2.1, the table), as multipliers the sim applies. Speed never makes
 * a core hotter: it drives the rods (and later the crane) faster, so a SCRAM lands sooner.
 *
 * @param rodSpeed   control rod drive speed (1 none; Oritech's speed addon raises it)
 * @param burnup     share of a rod one unit of flux uses (1 none; efficiency lowers it, so rods last longer)
 * @param capacity   column heat limit and boiler draw (1 none)
 * @param maxGrid    the widest grid the console addresses: 15, two columns more a side with chambers, 19 at most
 * @param yield      outgasser output and breeder dose per neutron (1 none; #2775)
 */
public record Boost(double rodSpeed, double burnup, double capacity, int maxGrid, double yield) {
    public static final int BASE_GRID = 15, MAX_GRID = 19;
    public static final Boost NONE = new Boost(1, 1, 1, BASE_GRID, 1);

    public Boost {
        rodSpeed = Math.max(0.1, rodSpeed);
        burnup = Math.max(0.1, burnup);
        capacity = Math.max(0.1, capacity);
        maxGrid = Math.max(3, Math.min(MAX_GRID, maxGrid));
        yield = Math.max(0, yield);
    }
}

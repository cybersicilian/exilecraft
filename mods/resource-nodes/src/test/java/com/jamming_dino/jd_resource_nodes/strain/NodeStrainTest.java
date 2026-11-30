package com.jamming_dino.jd_resource_nodes.strain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class NodeStrainTest {
    private static final int BASE = 600;
    private final NodeStrain strain = new NodeStrain(StrainRules.DEFAULT);

    @Test
    void reservesAndYieldsFollowPurity() {
        assertEquals(64, strain.reserve(Purity.IMPURE));
        assertEquals(160, strain.reserve(Purity.NORMAL));
        assertEquals(400, strain.reserve(Purity.PURE));
        assertEquals(1, strain.yield(Purity.IMPURE));
        assertEquals(2, strain.yield(Purity.NORMAL));
        assertEquals(4, strain.yield(Purity.PURE));
    }

    @Test
    void aFreshNodeRefillsAtTheBaseTime() {
        for (Purity purity : Purity.values()) {
            assertEquals(BASE, strain.refillTicks(BASE, 0, purity));
        }
    }

    @Test
    void refillStretchesWithStrain() {
        // base x (1 + strain / reserve x 3)
        assertEquals(1050, strain.refillTicks(BASE, 16, Purity.IMPURE));  // a quarter: x1.75
        assertEquals(1500, strain.refillTicks(BASE, 32, Purity.IMPURE));  // half: x2.5
        assertEquals(1500, strain.refillTicks(BASE, 80, Purity.NORMAL));
        assertEquals(1500, strain.refillTicks(BASE, 200, Purity.PURE));
        int previous = 0;
        for (int s = 0; s < 64; s++) {
            int ticks = strain.refillTicks(BASE, s, Purity.IMPURE);
            assertTrue(ticks > previous, "refill must slow with every harvest");
            previous = ticks;
        }
        assertEquals(BASE * 4, strain.refillTicks(BASE, 64, Purity.IMPURE), "the curve tops out at x4");
        assertEquals(BASE * 4, strain.refillTicks(BASE, 1000, Purity.IMPURE), "strain past the reserve counts as the reserve");
    }

    @Test
    void aNodeIsSpentAfterExactlyItsReserve() {
        for (Purity purity : Purity.values()) {
            double s = 0;
            int harvests = 0;
            while (!strain.isSpent(s, purity)) {
                assertEquals(strain.reserve(purity) - harvests, strain.harvestsLeft(s, purity));
                s = strain.afterHarvest(s);
                harvests++;
            }
            assertEquals(strain.reserve(purity), harvests);
            assertEquals(0, strain.harvestsLeft(s, purity));
        }
    }

    @Test
    void totalYieldBeforeSpentIsReserveTimesYield() {
        assertEquals(64, strain.reserve(Purity.IMPURE) * strain.yield(Purity.IMPURE));
        assertEquals(320, strain.reserve(Purity.NORMAL) * strain.yield(Purity.NORMAL));
        assertEquals(1600, strain.reserve(Purity.PURE) * strain.yield(Purity.PURE));
    }

    @Test
    void reliefIsProportionalToPowerAndCapsAtTheRatedDraw() {
        int rated = StrainRules.DEFAULT.ratedDrawFe();
        assertEquals(0, strain.reliefFromPower(0, BASE));
        assertEquals(1.0 / BASE, strain.reliefFromPower(rated, BASE), 1e-12);
        assertEquals(0.5 / BASE, strain.reliefFromPower(rated / 2, BASE), 1e-12);
        assertEquals(1.0 / BASE, strain.reliefFromPower(rated * 10L, BASE), 1e-12, "no more relief above the rated draw");
        assertEquals(0, strain.relieve(0.0001, strain.reliefFromPower(rated, BASE)), "strain never goes below zero");
        assertEquals(rated, strain.drawFor(0.5));
        assertEquals(0, strain.drawFor(0), "no strain, no draw");
    }

    @Test
    void aPureNodeAtTheRatedDrawHoldsSteadyAtItsBaseRate() {
        int rated = StrainRules.DEFAULT.ratedDrawFe();
        double s = 0;
        for (int cycle = 0; cycle < 1000; cycle++) {
            int refill = strain.refillTicks(BASE, s, Purity.PURE);
            assertEquals(BASE, refill, "a held node refills at the base time, cycle " + cycle);
            s = strain.afterHarvest(s);
            for (int t = 0; t < refill; t++) {
                s = strain.relieve(s, strain.reliefFromPower(rated, BASE));
            }
            assertFalse(strain.isSpent(s, Purity.PURE));
        }
        assertEquals(0, s, 1e-6, "strain does not creep up over a thousand harvests");
    }

    @Test
    void unpoweredNodesGiveExactlyTheirReserve() {
        assertEquals(strain.reserve(Purity.IMPURE), harvestsUntilSpent(0, 100_000));
    }

    @Test
    void partPowerSettlesAtASlowerSteadyRate() {
        // Relief f per base time against one strain per refill settles where f x (1 + 3 s / R) = 1, so any share
        // above 1 / (1 + stretch) = a quarter holds a node at a slower rate; half power holds it at twice the base.
        int rated = StrainRules.DEFAULT.ratedDrawFe();
        assertEquals(2000, harvestsUntilSpent(rated / 2, 2000), "half power never spends the node");
        double s = settle(rated / 2, 2000);
        assertEquals(2 * BASE, strain.refillTicks(BASE, s, Purity.IMPURE), 2, "half power holds at twice the base time");
    }

    @Test
    void underAQuarterPowerANodeStillRunsOutJustLater() {
        int rated = StrainRules.DEFAULT.ratedDrawFe();
        int fifth = harvestsUntilSpent(rated / 5, 100_000);
        assertTrue(fifth > strain.reserve(Purity.IMPURE), "a fifth of the power stretches the node (" + fifth + ")");
        assertTrue(fifth < 100_000, "but does not hold it");
    }

    @Test
    void aSpentNodeRevivesOncePowerTakesStrainBelowTheReserve() {
        int rated = StrainRules.DEFAULT.ratedDrawFe();
        double s = strain.reserve(Purity.IMPURE);
        assertTrue(strain.isSpent(s, Purity.IMPURE));
        s = strain.relieve(s, strain.reliefFromPower(rated, BASE));
        assertFalse(strain.isSpent(s, Purity.IMPURE));
    }

    @Test
    void reliefFromAnySourceTakesStrainOffAndNeverBelowZero() {
        assertEquals(7.5, strain.relieve(10, 2.5), 1e-12);
        assertEquals(0, strain.relieve(3, 50), "relief past the strain stops at zero");
        assertEquals(10, strain.relieve(10, -4), "negative relief does nothing");
        assertEquals(10, strain.relieve(10, 0));
        // A whole-harvest relief (a ritual, a fertilizer) revives a spent node at once.
        assertFalse(strain.isSpent(strain.relieve(strain.reserve(Purity.NORMAL), 1), Purity.NORMAL));
    }

    @Test
    void rulesRejectNonsense() {
        assertThrows(IllegalArgumentException.class, () -> new StrainRules(0, 160, 400, 1, 2, 4, 3, 128));
        assertThrows(IllegalArgumentException.class, () -> new StrainRules(64, 160, 400, -1, 2, 4, 3, 128));
        assertThrows(IllegalArgumentException.class, () -> new StrainRules(64, 160, 400, 1, 2, 4, Double.NaN, 128));
        assertThrows(IllegalArgumentException.class, () -> new StrainRules(64, 160, 400, 1, 2, 4, 3, 0));
    }

    /** Harvest an impure node whenever it refills, with a pressurizer at the given draw, until spent or the cap. */
    private int harvestsUntilSpent(int drawFe, int cap) {
        double s = 0;
        int harvests = 0;
        while (!strain.isSpent(s, Purity.IMPURE) && harvests < cap) {
            s = cycle(s, drawFe);
            harvests++;
        }
        return harvests;
    }

    /** Strain before the next harvest after the given number of harvests at the given draw. */
    private double settle(int drawFe, int harvests) {
        double s = 0;
        for (int i = 0; i < harvests; i++) {
            s = cycle(s, drawFe);
        }
        return s;
    }

    /** One harvest and its refill, powered at the given draw. */
    private double cycle(double s, int drawFe) {
        int refill = strain.refillTicks(BASE, s, Purity.IMPURE);
        s = strain.afterHarvest(s);
        for (int t = 0; t < refill && s > 0; t++) {
            s = strain.relieve(s, strain.reliefFromPower(drawFe, BASE));
        }
        return s;
    }
}

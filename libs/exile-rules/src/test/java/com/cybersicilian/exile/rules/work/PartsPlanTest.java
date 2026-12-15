package com.cybersicilian.exile.rules.work;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

class PartsPlanTest {
    @Test
    void aPlanSharesTheWholePass() {
        for (PartsPlan plan : PartsPlan.values()) {
            for (int pieces = 0; pieces <= 16; pieces++) {
                assertEquals(pieces, Arrays.stream(plan.split(pieces)).sum(), plan + " of " + pieces);
            }
        }
    }

    @Test
    void theSharesFollowThePlan() {
        assertArrayEquals(new int[] {8, 0, 0, 0}, PartsPlan.PLATES.split(8));
        assertArrayEquals(new int[] {0, 8, 0, 0}, PartsPlan.RODS.split(8));
        assertArrayEquals(new int[] {0, 0, 8, 0}, PartsPlan.WIRE.split(8));
        assertArrayEquals(new int[] {0, 0, 0, 8}, PartsPlan.SCREWS.split(8));
        assertArrayEquals(new int[] {2, 2, 2, 2}, PartsPlan.KIT.split(8), "a kit is a quarter of each");
        assertArrayEquals(new int[] {3, 1, 1, 1}, PartsPlan.KIT.split(6), "the remainder stays plates");
        assertArrayEquals(new int[] {0, 0, 0, 0}, PartsPlan.KIT.split(0));
    }

    @Test
    void aSavedPlanKeepsItsMeaning() {
        assertEquals(PartsPlan.PLATES, PartsPlan.of(PartsPlan.values().length));
        assertEquals(4, PartsPlan.KIT.ordinal(), "the kit comes last");
        assertTrue(PartsPlan.KIT.cuts(PartsPlan.Part.SCREW));
        assertFalse(PartsPlan.PLATES.cuts(PartsPlan.Part.WIRE));
    }

    @Test
    void theBeamCutsSheetAndBarOnlyToWhatTheyReach() {
        for (PartsPlan.Part p : PartsPlan.Part.values()) assertEquals(p, PartsPlan.reach(PartsPlan.Bar.INGOT, p), "an ingot cuts to anything");
        assertEquals(PartsPlan.Part.WIRE, PartsPlan.reach(PartsPlan.Bar.PLATE, PartsPlan.Part.WIRE));
        assertEquals(PartsPlan.Part.PLATE, PartsPlan.reach(PartsPlan.Bar.PLATE, PartsPlan.Part.SCREW), "a plate asked for screws stays a plate");
        assertEquals(PartsPlan.Part.SCREW, PartsPlan.reach(PartsPlan.Bar.ROD, PartsPlan.Part.SCREW));
        assertEquals(PartsPlan.Part.ROD, PartsPlan.reach(PartsPlan.Bar.ROD, PartsPlan.Part.PLATE), "a rod asked for plates stays a rod");
        assertTrue(PartsPlan.WIRE.works(PartsPlan.Bar.PLATE));
        assertFalse(PartsPlan.PLATES.works(PartsPlan.Bar.PLATE), "plates to plates is no work");
        assertFalse(PartsPlan.WIRE.works(PartsPlan.Bar.ROD));
        assertTrue(PartsPlan.KIT.works(PartsPlan.Bar.ROD));
        assertTrue(PartsPlan.PLATES.works(PartsPlan.Bar.INGOT));
    }

    @Test
    void theShopCutsAsTheMachinesDo() {
        assertEquals(2, Stock.MACHINE_SHOP.yield(2), "no yield over the rolling mill's");
        assertEquals(0, Stock.MACHINE_SHOP.strokes(), "it runs on its own");
        assertTrue(Stock.MACHINE_SHOP.batch() > Stock.CRANK_BENCH.batch());
    }
}

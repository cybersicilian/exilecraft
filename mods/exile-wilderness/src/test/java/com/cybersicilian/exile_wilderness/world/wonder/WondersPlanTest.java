package com.cybersicilian.exile_wilderness.world.wonder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile_wilderness.world.noise.HollowShape.Rect;
import com.cybersicilian.exile_wilderness.world.olsyippius.OlsyippiusPlan;
import com.cybersicilian.exile_wilderness.world.thanok.ThanokPlan;
import com.cybersicilian.exile_wilderness.world.wonder.SiteSearch.Site;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * The plans of the two wonders, walked without Minecraft (#2265, #2267): what a start can reach, that Olsyippius can
 * be climbed on foot from the quay to the crown, that the lifts' landings meet the stair, and that the site searches
 * answer in their rings.
 */
class WondersPlanTest {
    /** A structure start reaches eight chunks from its own. */
    static final int CHUNKS = 8;
    static final int[][] SIDES = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    @Test
    void everyPartOfThanokIsWithinItsStartsReach() {
        for (int[] site : new int[][] {{6003, -1234}, {-5871, 15}, {0, 6400}}) {
            for (ThanokPlan.Part p : ThanokPlan.Part.values()) {
                int cx = (site[0] + p.dx) >> 4;
                int cz = (site[1] + p.dz) >> 4;
                Rect a = p.area;
                for (int x : new int[] {a.minX(), a.maxX()}) {
                    for (int z : new int[] {a.minZ(), a.maxZ()}) {
                        assertTrue(Math.abs(((site[0] + x) >> 4) - cx) <= CHUNKS && Math.abs(((site[1] + z) >> 4) - cz) <= CHUNKS,
                                p.id() + " reaches past its start at " + x + ", " + z);
                    }
                }
                assertTrue(a.minX() <= p.dx && p.dx <= a.maxX() && a.minZ() <= p.dz && p.dz <= a.maxZ(),
                        p.id() + "'s start is outside its own area");
            }
        }
    }

    @Test
    void thanoksRiverIsCrossedOnlyByItsBridges() {
        for (int bx : ThanokPlan.BRIDGES) {
            assertTrue(ThanokPlan.channel(bx, ThanokPlan.RIVER_Z), "the river runs under the bridge at " + bx);
            for (int z = ThanokPlan.RIVER_Z - ThanokPlan.RIVER_HALF - 1; z <= ThanokPlan.RIVER_Z + ThanokPlan.RIVER_HALF + 1; z++) {
                assertEquals(bx, ThanokPlan.bridge(bx, z), "the bridge at " + bx + " spans z " + z);
            }
        }
        for (int fx : ThanokPlan.FEEDERS) {
            assertTrue(ThanokPlan.channel(fx, 0) && ThanokPlan.decked(fx, 0), "the feeder at " + fx + " runs under its forge-hall");
            assertTrue(ThanokPlan.bank(fx + ThanokPlan.FEEDER_HALF + 1, ThanokPlan.FEEDER_NORTH + 4), "a feeder has banks");
        }
        assertTrue(ThanokPlan.roof(0, 0, ThanokPlan.FULL_HEIGHT) > ThanokPlan.roof(150, 0, ThanokPlan.FULL_HEIGHT),
                "the roof is highest over the middle");
    }

    /** The stair as a walker meets it: a lane column in a turn, or the floor at the door (turn 0, before the first step). */
    private static int height(int x, int z, int turn) {
        int s = OlsyippiusPlan.surface(x, z, turn);
        return s < 0 && turn == 0 ? 2 * OlsyippiusPlan.BASE : s;
    }

    @Test
    void theSpiresStairClimbsFromTheDoorToTheCrownHalfABlockAStep() {
        int turns = (OlsyippiusPlan.CROWN - OlsyippiusPlan.BASE) * 2 / OlsyippiusPlan.STEPS + 2;
        Set<Long> seen = new HashSet<>();
        ArrayDeque<int[]> open = new ArrayDeque<>();
        open.add(new int[] {0, OlsyippiusPlan.CORE, 0});
        int top = 0;
        while (!open.isEmpty()) {
            int[] at = open.poll();
            int here = height(at[0], at[1], at[2]);
            top = Math.max(top, here);
            for (int[] d : SIDES) {
                int x = at[0] + d[0];
                int z = at[1] + d[1];
                if (!OlsyippiusPlan.lane(x, z)) {
                    continue;
                }
                for (int turn = Math.max(0, at[2] - 1); turn <= Math.min(turns, at[2] + 1); turn++) {
                    int there = height(x, z, turn);
                    if (there >= 0 && Math.abs(there - here) <= 1 && seen.add(((long) turn << 40) ^ ((long) (x + 64) << 20) ^ (z + 64))) {
                        open.add(new int[] {x, z, turn});
                    }
                }
            }
        }
        assertEquals(2 * OlsyippiusPlan.CROWN, top, "the stair is walked to the crown's deck");
    }

    @Test
    void liftsAndBalconiesMeetTheStairAtTheSouth() {
        Set<Integer> south = new HashSet<>();
        for (int turn = 0; turn < 20; turn++) {
            south.add(height(0, OlsyippiusPlan.CORE, turn));
        }
        int last = 0;
        for (int[] lift : OlsyippiusPlan.LIFTS) {
            assertTrue(lift[0] > last && lift[1] > lift[0], "the lifts stand one over another");
            last = lift[1] + RopeLift.HEAD + 2;
            for (int y : lift) {
                assertTrue(y < OlsyippiusPlan.BASE || south.contains(2 * y), "the stair passes the lift's floor at " + y);
            }
        }
        assertTrue(last < 272, "the lifts stay under the Welkin's floor: a car cannot pass the cloud");
        for (int y : OlsyippiusPlan.BALCONIES) {
            assertTrue(south.contains(2 * y), "the stair passes the balcony's door at " + y);
        }
        assertTrue(RopeLift.REACH < OlsyippiusPlan.CORE, "a lift's head fits inside the stair");
    }

    @Test
    void everyGateHasARampDownToTheQuay() {
        int d = OlsyippiusPlan.DRUM;
        for (int[] gate : new int[][] {{d, 0}, {0, d}, {-d, 0}, {0, -d}}) {
            assertEquals(2 * OlsyippiusPlan.CITY, OlsyippiusPlan.ramp(gate[0], gate[1]), "a ramp's head is level with the city");
            Set<Long> seen = new HashSet<>();
            ArrayDeque<int[]> open = new ArrayDeque<>();
            open.add(gate);
            int low = Integer.MAX_VALUE;
            while (!open.isEmpty()) {
                int[] at = open.poll();
                int here = OlsyippiusPlan.ramp(at[0], at[1]);
                low = Math.min(low, here);
                for (int[] s : SIDES) {
                    int x = at[0] + s[0];
                    int z = at[1] + s[1];
                    if (OlsyippiusPlan.shelf(x, z) && Math.abs(OlsyippiusPlan.ramp(x, z) - here) <= 1
                            && seen.add(((long) (x + 512) << 20) ^ (z + 512))) {
                        open.add(new int[] {x, z});
                    }
                }
            }
            assertEquals(2 * OlsyippiusPlan.QUAY, low, "the ramp from the gate at " + gate[0] + ", " + gate[1] + " reaches the quay");
        }
        assertTrue(OlsyippiusPlan.REACH + 15 <= CHUNKS * 16, "the citadel is within its start's reach");
        assertTrue(OlsyippiusPlan.pier(0, OlsyippiusPlan.PIER_END) && !OlsyippiusPlan.pier(40, OlsyippiusPlan.PIER_END));
    }

    @Test
    void theSearchesAnswerInTheirRings() {
        Site stack = SiteSearch.olsyippius(2027L, (x, z) -> 40);
        double r = Math.hypot(stack.x(), stack.z());
        assertTrue(SiteSearch.atSea(stack) && r >= SiteSearch.STACK_INNER - 1 && r <= SiteSearch.STACK_OUTER + 1, "the stack: " + stack);
        assertTrue(!SiteSearch.atSea(SiteSearch.olsyippius(2027L, (x, z) -> 70)), "no sea, and it says so");
        Site mines = SiteSearch.thanok(2027L, (x, z) -> 200, ThanokPlan.RADIUS, ThanokPlan.CENTRE_Y, ThanokPlan.FULL_HEIGHT,
                ThanokPlan.MIN_HEIGHT, ThanokPlan.SQUARENESS);
        r = Math.hypot(mines.x(), mines.z());
        assertTrue(r >= SiteSearch.THANOK_INNER - 1 && r <= SiteSearch.THANOK_OUTER + 1, "the mines: " + mines);
        assertEquals(ThanokPlan.FULL_HEIGHT, mines.level(), "under high ground the cavern is cut to its full height");
        Site low = SiteSearch.thanok(2027L, (x, z) -> 70, ThanokPlan.RADIUS, ThanokPlan.CENTRE_Y, ThanokPlan.FULL_HEIGHT,
                ThanokPlan.MIN_HEIGHT, ThanokPlan.SQUARENESS);
        assertTrue(low.level() < ThanokPlan.FULL_HEIGHT && low.level() >= ThanokPlan.MIN_HEIGHT, "under low ground the roof comes down");
    }
}

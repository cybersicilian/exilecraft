package com.cybersicilian.exile.rules.defence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class EdgeWalkTest {
    static final int OUTER = 16, INNER = 2;

    /** Blocks as the walk sees them: solid, how high their collision rises, fluid, too hard to breach, too deep to dig. */
    enum Cell {
        AIR(false, 0, false, false, false),
        DIRT(true, 1, false, false, false),
        STONE(true, 1, false, true, true),
        PLANKS(true, 1, false, false, false),
        FENCE(true, 1.5, false, false, false),
        SLAB(true, 0.5, false, true, true),
        WATER(false, 0, true, false, true);

        final boolean solid, fluid, hard, deep;
        final double rise;

        Cell(boolean solid, double rise, boolean fluid, boolean hard, boolean deep) {
            this.solid = solid;
            this.rise = rise;
            this.fluid = fluid;
            this.hard = hard;
            this.deep = deep;
        }
    }

    /** One bearing: flat dirt ground whose top block is y -1 (a walker stands at 0), changed per test. */
    static final class Grid implements EdgeWalk.Bearing {
        final Map<Long, Cell> cells = new HashMap<>();
        /** Blocks with their own lip over the outer face (barbed coping). */
        final Set<Long> coping = new HashSet<>();
        int guns;
        int unloadedFrom = Integer.MAX_VALUE;
        /** Spots a listening drum hears (#1946). */
        final Set<Long> drummed = new HashSet<>();
        /** Spots with a trap a walker would cross (#1912). */
        final Set<Long> trapped = new HashSet<>();

        Grid() {
            for (int r = 0; r <= OUTER + 1; r++) column(r, -8, -1, Cell.DIRT);
        }

        Grid set(int r, int y, Cell c) {
            cells.put(((long) r << 32) | (y & 0xffffffffL), c);
            return this;
        }

        Grid column(int r, int from, int to, Cell c) {
            for (int y = from; y <= to; y++) set(r, y, c);
            return this;
        }

        Cell at(int r, int y) {
            return cells.getOrDefault(((long) r << 32) | (y & 0xffffffffL), Cell.AIR);
        }

        @Override public boolean loaded(int r) { return r < unloadedFrom; }
        @Override public int ground(int r) {
            int y = 32;
            while (y > -8 && !at(r, y - 1).solid && !at(r, y - 1).fluid) y--;
            return y;
        }
        @Override public boolean solid(int r, int y) { return at(r, y).solid; }
        @Override public double rise(int r, int y) { return at(r, y).rise; }
        @Override public boolean fluid(int r, int y) { return at(r, y).fluid; }
        @Override public boolean hard(int r, int y) { return at(r, y).hard; }
        @Override public boolean deep(int r, int y) { return at(r, y).deep; }
        @Override public int guns(int r, int y) { return guns; }
        @Override public boolean overhangs(int r, int y) { return coping.contains(((long) r << 32) | (y & 0xffffffffL)); }
        @Override public boolean heard(int r, int y) { return drummed.contains(((long) r << 32) | (y & 0xffffffffL)); }
        @Override public int traps(int r, int y) { return trapped.contains(((long) r << 32) | (y & 0xffffffffL)) ? 1 : 0; }

        Grid coping(int r, int y) {
            set(r, y, Cell.STONE);
            coping.add(((long) r << 32) | (y & 0xffffffffL));
            return this;
        }
    }

    static Front walk(Grid g) {
        return EdgeWalk.walk(g, OUTER, INNER);
    }

    @Test
    void openGroundReadsOpen() {
        Front f = walk(new Grid());
        assertFalse(f.walled());
        assertEquals(Front.OPEN, f);
    }

    @Test
    void aStoneWallWithALipAndAFootingReadsAllThree() {
        Grid g = new Grid().column(10, -3, 2, Cell.STONE).set(11, 2, Cell.STONE);
        Front f = walk(g);
        assertEquals(3, f.wall(), 1e-9);
        assertTrue(f.walled() && f.hard() && f.lip());
        assertEquals(Front.DEEP, f.footing());
    }

    @Test
    void aPlankWallOnDirtIsSoftLiplessAndShallow() {
        Front f = walk(new Grid().column(10, 0, 1, Cell.PLANKS));
        assertEquals(2, f.wall(), 1e-9);
        assertTrue(f.walled());
        assertFalse(f.hard() || f.lip());
        assertEquals(0, f.footing());
    }

    @Test
    void aDrumHeardUnderAShallowWallReadsHeard() {
        Grid g = new Grid().column(10, 0, 1, Cell.PLANKS);
        assertFalse(walk(g).heard(), "no drum, nothing heard");
        g.drummed.add((10L << 32) | (-1 & 0xffffffffL)); // the block under the wall's foot
        Front f = walk(g);
        assertTrue(f.heard() && f.sapperAnswered(), "a drum that hears under the wall answers the sapper: " + f);
        assertEquals(0, f.footing(), "the footing is as shallow as ever");
    }

    @Test
    void trapsOnTheWayInAreCountedUpToTheWall() {
        Grid g = new Grid().column(10, 0, 2, Cell.STONE);
        for (int r = 11; r <= 14; r++) g.trapped.add((long) r << 32); // wire at the walker's feet, outside the wall
        g.trapped.add(6L << 32); // and one inside, which the walk never reaches
        assertEquals(4, walk(g).traps(), "the killing ground before the wall");
        Grid open = new Grid();
        open.trapped.add(8L << 32);
        Front f = walk(open);
        assertEquals(1, f.traps());
        assertFalse(f.walled());
    }

    @Test
    void oneBadBlockMakesTheWallSoft() {
        Front f = walk(new Grid().column(10, 0, 2, Cell.STONE).set(10, 1, Cell.PLANKS));
        assertFalse(f.hard(), "a plank gate in a stone wall is the breachers' way in");
    }

    @Test
    void aFenceStopsAWalkerAtOneAndAHalf() {
        Front f = walk(new Grid().set(10, 0, Cell.FENCE));
        assertEquals(1.5, f.wall(), 1e-9);
        assertTrue(f.walled());
    }

    @Test
    void oneBlockOrASlabIsAStepNotAWall() {
        assertFalse(walk(new Grid().set(10, 0, Cell.STONE)).walled());
        assertFalse(walk(new Grid().set(10, 0, Cell.SLAB)).walled());
    }

    @Test
    void aHillIsClimbedAndACliffIsAWall() {
        Grid hill = new Grid();
        for (int r = 12, h = 0; r >= INNER; r--, h++) hill.column(r, 0, Math.min(h, 6), Cell.STONE);
        assertFalse(walk(hill).walled(), "one block a column is a slope a mob walks up");
        Grid cliff = new Grid();
        for (int r = INNER; r <= 10; r++) cliff.column(r, 0, 3, Cell.STONE);
        Front f = walk(cliff);
        assertEquals(4, f.wall(), 1e-9);
        assertTrue(f.hard() && !f.lip(), "stone a breacher can't break; no overhang");
    }

    @Test
    void aMoatIsSwumAndWaterUnderTheWallIsFooting() {
        Grid g = new Grid();
        for (int r = 11; r <= 13; r++) g.column(r, -3, -1, Cell.WATER);
        g.column(10, 0, 2, Cell.STONE).column(10, -3, -1, Cell.WATER);
        Front f = walk(g);
        assertEquals(3, f.wall(), 1e-9, "read from the water's surface, where the walker floats");
        assertEquals(Front.DEEP, f.footing());
    }

    @Test
    void aLipLowEnoughToBumpYourHeadIsTheBarrierItself() {
        Front f = walk(new Grid().column(10, 0, 1, Cell.STONE).set(11, 1, Cell.STONE));
        assertTrue(f.walled());
        assertFalse(f.lip(), "a block at head height is a lintel the walker meets first, not an overhang");
    }

    @Test
    void barbedCopingOnTopIsALipWhereverItStands() {
        Front f = walk(new Grid().column(10, 0, 2, Cell.STONE).coping(10, 3));
        assertEquals(4, f.wall(), 1e-9, "the coping is the wall's top course");
        assertTrue(f.lip(), "its own lip hangs over the outer face, with nothing beside it");
        Front low = walk(new Grid().column(10, 0, 0, Cell.STONE).coping(10, 1));
        assertTrue(low.walled() && low.lip(), "even a two-high wall a climber can't get over");
        Front under = walk(new Grid().column(10, 0, 3, Cell.STONE).coping(10, 1));
        assertFalse(under.lip(), "coping laid lower down the wall is no lip at its top");
    }

    @Test
    void aDitchIsDroppedIntoAndClimbedOutOfOnlyByItsSteps() {
        Grid g = new Grid();
        for (int r = 9; r <= 12; r++) g.column(r, -3, -1, Cell.AIR);
        assertTrue(walk(g).walled(), "a three-deep ditch's far side is a wall to a walker in it");
        Grid shallow = new Grid().column(10, -1, -1, Cell.AIR);
        assertFalse(walk(shallow).walled(), "a one-deep dip is stepped out of");
    }

    @Test
    void unloadedGroundReadsOpenAndGunsAreCounted() {
        Grid g = new Grid().column(10, 0, 2, Cell.STONE);
        g.unloadedFrom = 12;
        assertEquals(Front.OPEN, walk(g));
        Grid guarded = new Grid().column(10, 0, 2, Cell.STONE);
        guarded.guns = 2;
        assertEquals(2, walk(guarded).guns());
        assertThrows(IllegalArgumentException.class, () -> EdgeWalk.walk(new Grid(), 4, 4));
    }
}

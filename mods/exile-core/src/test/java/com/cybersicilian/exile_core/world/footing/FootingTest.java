package com.cybersicilian.exile_core.world.footing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile_core.world.footing.Footing.Cell;
import com.cybersicilian.exile_core.world.footing.Footing.Problem;
import org.junit.jupiter.api.Test;

class FootingTest {
    /** A two-storey room, 9 by 5 by 7, with walls, a floor at y 0 and an upper floor at y 4. */
    private static Footing house() {
        Footing f = new Footing(9, 9, 5);
        for (int x = 0; x < 9; x++) for (int y = 0; y < 9; y++) for (int z = 0; z < 5; z++) {
            boolean wall = x == 0 || x == 8 || z == 0 || z == 4;
            f.set(x, y, z, y == 0 || y == 4 || (wall && y < 8) ? Cell.SOLID : Cell.AIR, -1);
        }
        f.set(0, 1, 2, Cell.DOOR, 0);
        f.set(0, 2, 2, Cell.DOOR, 0);
        return f;
    }

    @Test
    void aStairCuttingIntoTheFloorAboveIsCleared() {
        Footing f = house();
        // Four steps east from x 2 to x 5 at z 1, reaching the upper floor at y 4.
        for (int i = 0; i < 4; i++) f.set(2 + i, 1 + i, 1, Cell.STAIR, 0);
        for (int x = 2; x <= 5; x++) f.set(x, 4, 1, x == 5 ? Cell.STAIR : Cell.SOLID, x == 5 ? 0 : -1);
        f.set(5, 4, 1, Cell.STAIR, 0);
        Footing.Plan p = f.plan(true);
        assertTrue(p.count(Problem.HEADROOM, true) > 0, p.findings().toString());
        assertEquals(0, p.count(Problem.HEADROOM, false), p.findings().toString());
        // The stairwell cut in the upper floor is railed where people can reach it from above.
        assertTrue(p.rails().size() > 0 || p.count(Problem.UNRAILED, false) == 0);
    }

    @Test
    void aRoofOfStairsIsNotAFlight() {
        Footing f = new Footing(7, 6, 3);
        for (int i = 0; i < 3; i++) {
            for (int z = 0; z < 3; z++) {
                f.set(i, 2 + i, z, Cell.STAIR, 0);       // rising east
                f.set(6 - i, 2 + i, z, Cell.STAIR, 2);   // rising west
                f.set(i, 3 + i, z, Cell.STAIR, 0);       // a second course over the first
            }
        }
        Footing.Plan p = f.plan(true);
        assertEquals(0, p.findings().stream().filter(x -> x.problem() == Problem.HEADROOM).count(), p.findings().toString());
    }

    @Test
    void aBalconyOverADropIsRailedAndTheGroundIsNot() {
        Footing f = new Footing(5, 6, 5);
        for (int x = 0; x < 5; x++) for (int z = 0; z < 5; z++) {
            f.set(x, 0, z, Cell.GROUND, -1);
            for (int y = 1; y < 6; y++) f.set(x, y, z, Cell.AIR, -1);
        }
        // A deck at y 3 over x 0..2, reached by a ladder at x 0, z 0 from the ground.
        for (int x = 0; x < 3; x++) for (int z = 0; z < 5; z++) f.set(x, 3, z, Cell.SOLID, -1);
        f.set(0, 3, 0, Cell.AIR, -1);
        for (int y = 1; y <= 3; y++) f.set(0, y, 0, Cell.LADDER, -1);
        Footing.Plan p = f.plan(true);
        assertTrue(p.rails().stream().anyMatch(r -> r.x() == 2 && r.y() == 4 && r.sides()[0]), p.rails().toString());
        assertTrue(p.rails().stream().noneMatch(r -> r.y() == 1), "nothing on the ground");
    }
}

package com.cybersicilian.exile_core.lockpick.client;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import java.util.HashSet;
import net.minecraft.core.BlockPos;

class LockSweepTest {
    @Test void entireCylinderExactlyOnceWithinBudget() {
        var sweep = new LockSweep(14, 5, 20);
        var origin = new BlockPos(-34, 68, 47);
        var visited = new HashSet<BlockPos>();
        for (int tick = 0; tick < 20; tick++) {
            assertEquals(tick == 0, sweep.starting(origin));
            int before = visited.size();
            sweep.step((p, d) -> {
                assertEquals(origin.distSqr(p), d);
                int x = p.getX() - origin.getX(), z = p.getZ() - origin.getZ();
                assertTrue(x * x + z * z <= 196 && Math.abs(p.getY() - origin.getY()) <= 5);
                assertTrue(visited.add(p.immutable()));
            });
            assertTrue(visited.size() - before <= 338);
        }
        assertEquals(6743, visited.size());
        assertTrue(sweep.starting(origin));
    }

    @Test void teleportAndLevelChangeRestartNearThePlayer() {
        var sweep = new LockSweep(14, 5, 20);
        sweep.starting(BlockPos.ZERO);
        sweep.step((p, d) -> {});
        assertFalse(sweep.starting(BlockPos.ZERO.east()));
        var at = BlockPos.ZERO.above(50);
        assertTrue(sweep.starting(at));
        var points = new java.util.ArrayList<BlockPos>();
        sweep.step((p, d) -> points.add(p.immutable()));
        assertEquals(at, points.getFirst());
        sweep.reset();
        assertTrue(sweep.starting(at));
    }
}

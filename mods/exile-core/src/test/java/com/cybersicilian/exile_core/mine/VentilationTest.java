package com.cybersicilian.exile_core.mine;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.world.MineAir;
import com.cybersicilian.exile.rules.world.MineAir.Pocket;
import com.cybersicilian.exile_core.mine.Ventilation.Cell;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Random;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

class VentilationTest {
    @Test void cleanCutsSkipTheWalkButExistingGasStillClears() {
        var rules = MineAir.Rules.DEFAULT;
        assertEquals(Pocket.EMPTY, MineGas.ventilate(Pocket.EMPTY, () -> fail("unnecessary walk")));
        for (var before : new Pocket[]{Pocket.EMPTY, new Pocket(3, 2)}) {
            for (var face : MineAir.Face.values()) for (int y : new int[]{-10, 0, 35}) {
                var still = MineAir.mined(before, face, y, false, rules);
                for (boolean moving : new boolean[]{true, false})
                    assertEquals(MineAir.mined(before, face, y, moving, rules), MineGas.ventilate(still, () -> moving));
            }
        }
    }

    @Test void boundaryFanAndChangingSkyAreLive() {
        var face = new BlockPos(-16, -5, 31);
        assertTrue(Ventilation.walk(face, 1, p -> false, (p, room) -> p.equals(face.east()) ? Cell.FAN : Cell.WALL));
        assertFalse(Ventilation.walk(face, 1, p -> false, (p, room) -> Cell.WALL));
        assertTrue(Ventilation.walk(face, 1, p -> true, (p, room) -> fail("already outdoors")));
    }

    @Test void sameResultsAsOriginalWalkWithOneProbePerPosition() {
        var random = new Random(3798);
        for (int trial = 0; trial < 500; trial++) {
            int seed = random.nextInt(), reach = 1 + random.nextInt(96);
            var face = new BlockPos(trial - 250, -12, -16);
            Function<BlockPos, Cell> block = p -> {
                int v = Math.floorMod(Integer.rotateLeft(p.hashCode() ^ seed, 9) * 31, 100);
                return v == 0 ? Cell.FAN : v < 52 ? Cell.WALL : Cell.AIR;
            };
            Predicate<BlockPos> sky = p -> Math.floorMod(p.hashCode() + seed, 97) == 0;
            var visited = new HashSet<BlockPos>();
            boolean actual = Ventilation.walk(face, reach, sky, (p, room) -> {
                assertTrue(visited.add(p.immutable()), "duplicate neighbour read");
                return block.apply(p);
            });
            assertEquals(original(face, reach, sky, block), actual);
        }
    }

    private static boolean original(BlockPos face, int reach, Predicate<BlockPos> sky, Function<BlockPos, Cell> block) {
        var seen = new HashSet<BlockPos>();
        var queue = new ArrayDeque<BlockPos>();
        seen.add(face);
        queue.add(face);
        while (!queue.isEmpty()) {
            var at = queue.remove();
            if (sky.test(at)) return true;
            for (Direction side : Direction.values()) {
                var next = at.relative(side);
                if (seen.contains(next)) continue;
                var cell = block.apply(next);
                if (cell == Cell.FAN) return true;
                if (seen.size() < reach && cell == Cell.AIR) {
                    seen.add(next);
                    queue.add(next);
                }
            }
        }
        return false;
    }
}

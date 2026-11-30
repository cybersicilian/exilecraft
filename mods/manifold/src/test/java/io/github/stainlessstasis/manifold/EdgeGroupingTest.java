package io.github.stainlessstasis.manifold;

import io.github.stainlessstasis.manifold.rules.EdgeGrouping;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Which engine edges serve one foreign line (#1144). */
class EdgeGroupingTest {
    record Edge(String dimension, int x, int y, int z) {}

    private static List<List<Edge>> group(int radius, Edge... edges) {
        return EdgeGrouping.group(List.of(edges), (a, b) -> a.dimension().equals(b.dimension())
                && EdgeGrouping.within(radius, a.x(), a.y(), a.z(), b.x(), b.y(), b.z()));
    }

    @Test
    void aPressLinesTwoContainersAreOneLine() {
        Edge in = new Edge("overworld", 0, 64, 0), out = new Edge("overworld", 3, 63, 1);
        assertEquals(List.of(List.of(in, out)), group(8, in, out));
    }

    @Test
    void edgesChainAlongALongLine() {
        Edge a = new Edge("overworld", 0, 64, 0), b = new Edge("overworld", 8, 64, 0), c = new Edge("overworld", 16, 64, 0);
        assertEquals(List.of(List.of(a, b, c)), group(8, c, a, b).stream()
                .map(g -> g.stream().sorted((p, q) -> Integer.compare(p.x(), q.x())).toList()).toList());
    }

    @Test
    void farApartOrInAnotherDimensionAreSeparateLines() {
        Edge a = new Edge("overworld", 0, 64, 0), far = new Edge("overworld", 9, 64, 0);
        Edge nether = new Edge("the_nether", 0, 64, 0);
        assertEquals(List.of(List.of(a), List.of(far), List.of(nether)), group(8, a, far, nether));
    }

    @Test
    void theRadiusHoldsOnEveryAxis() {
        Edge a = new Edge("overworld", 0, 64, 0), above = new Edge("overworld", 0, 73, 0);
        assertEquals(2, group(8, a, above).size());
        assertEquals(1, group(9, a, above).size());
    }
}

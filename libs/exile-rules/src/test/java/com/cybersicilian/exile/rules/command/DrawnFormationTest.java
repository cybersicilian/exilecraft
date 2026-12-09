package com.cybersicilian.exile.rules.command;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.command.DrawnFormation.Kind;
import com.cybersicilian.exile.rules.command.DrawnFormation.P;
import com.cybersicilian.exile.rules.command.DrawnFormation.Shape;
import com.cybersicilian.exile.rules.command.DrawnFormation.Slot;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.function.DoubleFunction;
import org.junit.jupiter.api.Test;

class DrawnFormationTest {
    private static final double SPACING = 2;

    /** A stroke along f(t), t from 0 to 1 in {@code n} steps, each point jittered by up to {@code noise} blocks. */
    private static List<P> stroke(DoubleFunction<P> f, int n, double noise, long seed) {
        Random r = new Random(seed);
        List<P> out = new ArrayList<>();
        for (int i = 0; i <= n; i++) {
            P p = f.apply(i / (double) n);
            out.add(new P(p.x() + (r.nextDouble() * 2 - 1) * noise, p.z() + (r.nextDouble() * 2 - 1) * noise));
        }
        return out;
    }

    private static Shape one(List<P> s) { return DrawnFormation.reconcile(List.of(s)); }

    @Test
    void aNoisyLineIsALine() {
        Shape s = one(stroke(t -> new P(20 * t, 3 * t), 60, 0.25, 1));
        assertEquals(Kind.LINE, s.kind());
    }

    @Test
    void aNoisyArcIsAnArc() {
        Shape s = one(stroke(t -> new P(10 * Math.cos(Math.PI * t), 10 * Math.sin(Math.PI * t)), 80, 0.25, 2));
        assertEquals(Kind.ARC, s.kind());
        assertEquals(0, s.centre().x(), 1.0);
        assertEquals(0, s.centre().z(), 1.0);
        assertEquals(10, s.radius(), 1.0);
    }

    @Test
    void aNoisyClosedLoopIsARing() {
        Shape s = one(stroke(t -> new P(50 + 6 * Math.cos(2 * Math.PI * t), 50 + 6 * Math.sin(2 * Math.PI * t)), 80, 0.3, 3));
        assertEquals(Kind.RING, s.kind());
        assertEquals(50, s.centre().x(), 1.0);
        assertEquals(50, s.centre().z(), 1.0);
        assertEquals(6, s.radius(), 1.0);
    }

    @Test
    void aNoisyVIsAWedge() {
        Shape s = one(stroke(t -> t < 0.5 ? new P(20 * t, 20 * t) : new P(20 * t, 20 * (1 - t)), 80, 0.2, 4));
        assertEquals(Kind.WEDGE, s.kind());
        assertEquals(10, s.centre().x(), 1.0);
        assertEquals(10, s.centre().z(), 1.0);
    }

    @Test
    void twoParallelStrokesAreAColumn() {
        List<P> a = stroke(t -> new P(0, 20 * t), 40, 0.2, 5);
        List<P> b = stroke(t -> new P(4, 20 - 20 * t), 40, 0.2, 6);   // drawn back the other way
        Shape s = DrawnFormation.reconcile(List.of(a, b));
        assertEquals(Kind.COLUMN, s.kind());
        assertEquals(2, s.paths().size());
    }

    @Test
    void aScribbleStaysFreehand() {
        Shape s = one(stroke(t -> new P(24 * t, 3 * Math.sin(6 * Math.PI * t)), 120, 0.1, 7));
        assertEquals(Kind.FREEHAND, s.kind());
    }

    @Test
    void nUnitsGetNEvenlySpacedSlotsOnALine() {
        Shape s = one(stroke(t -> new P(20 * t, 0), 40, 0, 8));
        List<Slot> slots = DrawnFormation.slots(s, 5, SPACING);
        assertEquals(5, slots.size());
        for (int i = 1; i < slots.size(); i++) assertEquals(5, dist(slots.get(i - 1), slots.get(i)), 1e-6);
        assertEquals(0, slots.get(0).faceX(), 1e-6);
        assertEquals(-1, slots.get(0).faceZ(), 1e-6);   // drawn east, faces north
    }

    @Test
    void aShortLineRunsOnAtTheSquaresSpacing() {
        Shape s = one(stroke(t -> new P(4 * t, 0), 20, 0, 9));
        List<Slot> slots = DrawnFormation.slots(s, 6, SPACING);
        assertEquals(6, slots.size());
        for (int i = 1; i < slots.size(); i++) assertEquals(SPACING, dist(slots.get(i - 1), slots.get(i)), 1e-6);
    }

    @Test
    void aRingSpreadsEvenlyFacingOut() {
        Shape s = one(stroke(t -> new P(6 * Math.cos(2 * Math.PI * t), 6 * Math.sin(2 * Math.PI * t)), 80, 0, 10));
        List<Slot> slots = DrawnFormation.slots(s, 8, SPACING);
        assertEquals(8, slots.size());
        double first = dist(slots.get(0), slots.get(1));
        for (int i = 0; i < 8; i++) {
            Slot a = slots.get(i), b = slots.get((i + 1) % 8);
            assertEquals(first, dist(a, b), 1e-6);
            double outward = a.x() * a.faceX() + a.z() * a.faceZ();
            assertTrue(outward > 0, "faces out from the centre");
        }
    }

    @Test
    void aRingTooSmallForTheSquadGrows() {
        Shape s = one(stroke(t -> new P(2 * Math.cos(2 * Math.PI * t), 2 * Math.sin(2 * Math.PI * t)), 80, 0, 11));
        s = new Shape(Kind.RING, s.paths(), new P(0, 0), 2);
        List<Slot> slots = DrawnFormation.slots(s, 20, SPACING);
        assertEquals(20, slots.size());
        assertTrue(dist(slots.get(0), slots.get(1)) >= SPACING - 0.1);
    }

    @Test
    void aColumnSplitsItsUnitsBetweenItsLines() {
        Shape s = new Shape(Kind.COLUMN, List.of(List.of(new P(0, 0), new P(0, 10)), List.of(new P(4, 0), new P(4, 10))), new P(2, 5), 0);
        List<Slot> slots = DrawnFormation.slots(s, 7, SPACING);
        assertEquals(7, slots.size());
        long left = slots.stream().filter(x -> x.x() < 2).count();
        assertTrue(left == 3 || left == 4);
    }

    @Test
    void unitsTakeTheNearestSlots() {
        List<Slot> slots = List.of(new Slot(0, 0, 0, -1), new Slot(10, 0, 0, -1), new Slot(20, 0, 0, -1));
        List<P> units = List.of(new P(21, 1), new P(-1, 1), new P(9, 1));
        assertEquals("[2, 0, 1]", Arrays.toString(DrawnFormation.assign(units, slots)));
    }

    private static double dist(Slot a, Slot b) { return Math.hypot(a.x() - b.x(), a.z() - b.z()); }
}

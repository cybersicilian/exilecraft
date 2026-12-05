package com.cybersicilian.exile.rules.command;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.alchemy.Vec2;
import com.cybersicilian.exile.rules.command.DrawnFormation.Result;
import com.cybersicilian.exile.rules.command.DrawnFormation.Shape;
import com.cybersicilian.exile.rules.command.DrawnFormation.Slot;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;

class DrawnFormationTest {
    /** Hand jitter, in blocks, on every sample of a drawn stroke. */
    private static final double JITTER = 0.15;

    // --- strokes the way a hand draws them: points along a path, a little off ---

    private static Vec2 jitter(Random rnd, Vec2 p) {
        return new Vec2(p.x() + (rnd.nextDouble() - 0.5) * 2 * JITTER, p.y() + (rnd.nextDouble() - 0.5) * 2 * JITTER);
    }

    /** Samples about every half block along the straight runs between {@code corners}. */
    private static List<Vec2> walk(long seed, Vec2... corners) {
        Random rnd = new Random(seed);
        List<Vec2> out = new ArrayList<>();
        for (int i = 1; i < corners.length; i++) {
            Vec2 a = corners[i - 1], b = corners[i];
            int steps = Math.max(1, (int) Math.round(a.distance(b) / 0.5));
            for (int k = (i == 1 ? 0 : 1); k <= steps; k++) out.add(jitter(rnd, a.lerp(b, (double) k / steps)));
        }
        return out;
    }

    /** Samples about every half block round a circle from {@code from} to {@code to} degrees. */
    private static List<Vec2> round(long seed, Vec2 centre, double radius, double from, double to) {
        Random rnd = new Random(seed);
        List<Vec2> out = new ArrayList<>();
        int steps = (int) Math.ceil(Math.abs(Math.toRadians(to - from)) * radius / 0.5);
        for (int k = 0; k <= steps; k++) {
            double a = Math.toRadians(from + (to - from) * k / steps);
            out.add(jitter(rnd, new Vec2(centre.x() + radius * Math.cos(a), centre.y() + radius * Math.sin(a))));
        }
        return out;
    }

    private static Vec2 v(double x, double z) {
        return new Vec2(x, z);
    }

    private static List<Vec2> at(List<Slot> slots) {
        return slots.stream().map(Slot::at).toList();
    }

    private static double closest(List<Slot> slots) {
        double least = Double.MAX_VALUE;
        for (int i = 0; i < slots.size(); i++) {
            for (int j = i + 1; j < slots.size(); j++) least = Math.min(least, slots.get(i).at().distance(slots.get(j).at()));
        }
        return least;
    }

    // --- each shape ---

    @Test
    void aNoisyLineSnapsToAStraightLineBetweenItsEnds() {
        Result r = DrawnFormation.reconcile(walk(1, v(0, 0), v(20, 6)), 5);
        assertEquals(Shape.LINE, r.shape());
        assertEquals(5, r.slots().size());
        assertEquals(2, r.outline().size(), "a line is its two ends");
        Vec2 a = r.outline().get(0), b = r.outline().get(1);
        assertTrue(a.distance(v(0, 0)) < 0.5 && b.distance(v(20, 6)) < 0.5, "ends stay where they were drawn: " + r.outline());
        double dx = 20 / v(20, 6).length(), dz = 6 / v(20, 6).length();
        for (Slot s : r.slots()) {
            assertEquals(0, Math.abs(s.at().x() * dz - s.at().y() * dx), 0.4, "every slot sits on the line");
        }
    }

    @Test
    void aLineGivesEvenlySpacedSlotsAcrossItsWholeLength() {
        Result r = DrawnFormation.reconcile(walk(2, v(0, 0), v(24, 0)), 7);
        assertEquals(Shape.LINE, r.shape());
        double gap = r.slots().get(0).at().distance(r.slots().get(1).at());
        assertEquals(4, gap, 0.3, "24 blocks and seven units: six equal gaps of four");
        for (int i = 1; i < 7; i++) {
            assertEquals(gap, r.slots().get(i - 1).at().distance(r.slots().get(i).at()), 1e-9, "gap " + i);
        }
        assertEquals(24, r.slots().get(0).at().distance(r.slots().get(6).at()), 0.5);
    }

    @Test
    void aShortLineIsGrownSoUnitsStayASquaresSpacingApart() {
        Result r = DrawnFormation.reconcile(walk(3, v(0, 0), v(4, 0)), 6);
        assertEquals(Shape.LINE, r.shape());
        assertEquals(DrawnFormation.SPACING, closest(r.slots()), 1e-9, "never closer than the square's spacing");
        assertEquals(10, r.slots().get(0).at().distance(r.slots().get(5).at()), 1e-9, "five gaps of two");
        Vec2 middle = r.slots().get(0).at().lerp(r.slots().get(5).at(), 0.5);
        assertEquals(2, middle.x(), 0.4, "grown about its middle, not from one end");
    }

    @Test
    void aLineFacesTheLeftOfTheWayItWasDrawn() {
        Result east = DrawnFormation.reconcile(walk(4, v(0, 0), v(16, 0)), 4);
        for (Slot s : east.slots()) {
            assertEquals(0, s.facing().x(), 0.1);
            assertEquals(-1, s.facing().y(), 0.1, "west to east faces north (-z)");
        }
        Result west = DrawnFormation.reconcile(walk(4, v(16, 0), v(0, 0)), 4);
        for (Slot s : west.slots()) assertEquals(1, s.facing().y(), 0.1, "drawn the other way it faces the other way");
    }

    @Test
    void aNoisyArcSnapsToAnArcAndTheSlotsRideOnIt() {
        Vec2 centre = v(5, -3);
        Result r = DrawnFormation.reconcile(round(5, centre, 10, 20, 140), 9);
        assertEquals(Shape.ARC, r.shape());
        assertEquals(9, r.slots().size());
        for (Slot s : r.slots()) assertEquals(10, s.at().distance(centre), 0.6, "on the circle it was drawn round");
        Vec2 first = r.slots().get(0).at(), last = r.slots().get(8).at();
        assertEquals(Math.toRadians(20), Math.atan2(first.y() - centre.y(), first.x() - centre.x()), 0.1, "starts where the stroke did");
        assertEquals(Math.toRadians(140), Math.atan2(last.y() - centre.y(), last.x() - centre.x()), 0.1, "ends where the stroke did");
        assertTrue(closest(r.slots()) > 2.0 * 0.9, "no crowding: " + closest(r.slots()));
    }

    @Test
    void aRingSnapsToACircleWithEveryUnitFacingOutward() {
        Vec2 centre = v(-4, 7);
        Result r = DrawnFormation.reconcile(round(6, centre, 8, 0, 350), 12);
        assertEquals(Shape.RING, r.shape());
        assertEquals(12, r.slots().size());
        for (Slot s : r.slots()) {
            assertEquals(8, s.at().distance(centre), 0.5);
            Vec2 out = s.at().minus(centre);
            assertEquals(1, s.facing().dot(out.scale(1 / out.length())), 0.05, "faces away from the centre");
            assertEquals(1, s.facing().length(), 1e-9);
        }
        assertEquals(r.outline().get(0), r.outline().get(r.outline().size() - 1), "the outline closes on itself");
        double chord = r.slots().get(0).at().distance(r.slots().get(1).at());
        for (int i = 1; i < 12; i++) assertEquals(chord, r.slots().get(i - 1).at().distance(r.slots().get(i).at()), 1e-6, "evenly round");
    }

    @Test
    void aRingDrawnTheOtherWayRoundStillClosesAndFacesOut() {
        Vec2 centre = v(0, 0);
        Result r = DrawnFormation.reconcile(round(7, centre, 6, 360, 10), 8);
        assertEquals(Shape.RING, r.shape());
        for (Slot s : r.slots()) assertEquals(1, s.facing().dot(s.at().scale(1 / s.at().length())), 0.05);
    }

    @Test
    void aSmallRingWidensSoNoOneStandsOnAnother() {
        Result r = DrawnFormation.reconcile(round(8, v(0, 0), 3, 0, 355), 16);
        assertEquals(Shape.RING, r.shape());
        assertTrue(closest(r.slots()) >= DrawnFormation.SPACING - 1e-9, "closest pair " + closest(r.slots()));
    }

    @Test
    void aChevronSnapsToAWedgeWithItsPointWhereTheCornerWas() {
        Result r = DrawnFormation.reconcile(walk(9, v(-8, 8), v(0, 0), v(8, 8)), 9);
        assertEquals(Shape.WEDGE, r.shape());
        assertEquals(3, r.outline().size(), "two legs and the apex");
        assertTrue(r.outline().get(1).distance(v(0, 0)) < 0.7, "apex: " + r.outline().get(1));
        assertEquals(9, r.slots().size());
        assertEquals(0, r.slots().get(4).at().x(), 0.4, "the middle unit stands on the point");
        assertEquals(0, r.slots().get(4).at().y(), 0.5);
        for (Slot s : r.slots()) assertEquals(1, s.facing().length(), 1e-9);
        double left = r.slots().get(0).facing().x(), right = r.slots().get(8).facing().x();
        assertTrue(left < 0 && right > 0, "the legs fan outward: " + left + ", " + right);
    }

    @Test
    void aNarrowWedgeWithOneLongerLegIsStillAWedge() {
        Result r = DrawnFormation.reconcile(walk(10, v(-4, 12), v(0, 0), v(7, 17)), 7);
        assertEquals(Shape.WEDGE, r.shape());
    }

    @Test
    void aStrokeThatDoublesBackAlongsideItselfSnapsToAColumnOfTwoFiles() {
        Result r = DrawnFormation.reconcile(walk(11, v(0, 0), v(0, 16), v(4, 16), v(4, 0)), 8);
        assertEquals(Shape.COLUMN, r.shape());
        assertEquals(8, r.slots().size());
        Set<Long> files = new HashSet<>();
        for (Slot s : r.slots()) files.add(Math.round(s.at().x()));
        assertEquals(2, files.size(), "two files: " + files);
        double x0 = r.slots().get(0).at().x(), x1 = r.slots().get(1).at().x();
        assertEquals(4, Math.abs(x0 - x1), 0.6, "files as far apart as the stroke's legs");
        Vec2 f = r.slots().get(0).facing();
        assertEquals(0, r.slots().get(1).at().minus(r.slots().get(0).at()).dot(f), 1e-9, "a pair to a row, square to the files");
        assertEquals(16, Math.abs(r.slots().get(0).at().y() - r.slots().get(6).at().y()), 0.7, "four rows spread over the drawn length");
        assertEquals(1, Math.abs(f.y()), 0.05, "a column faces the way its files run");
    }

    @Test
    void aColumnWithAnOddUnitLeavesTheLastRowHalfFull() {
        Result r = DrawnFormation.reconcile(walk(12, v(0, 0), v(0, 12), v(3, 12), v(3, 0)), 5);
        assertEquals(Shape.COLUMN, r.shape());
        assertEquals(5, r.slots().size());
        assertTrue(closest(r.slots()) >= DrawnFormation.SPACING - 1e-9, "closest pair " + closest(r.slots()));
    }

    @Test
    void aScribbleStaysFreehandAndKeepsItsShape() {
        Random rnd = new Random(13);
        List<Vec2> scribble = new ArrayList<>();
        Vec2 p = v(0, 0);
        for (int i = 0; i < 60; i++) {
            p = v(p.x() + (rnd.nextDouble() - 0.5) * 8, p.y() + (rnd.nextDouble() - 0.5) * 8);
            scribble.add(p);
        }
        Result r = DrawnFormation.reconcile(scribble, 6);
        assertEquals(Shape.FREEHAND, r.shape());
        assertEquals(6, r.slots().size());
        assertTrue(r.outline().size() > 10, "the path is kept, not collapsed");
    }

    @Test
    void anSCurveIsNotForcedIntoAnArc() {
        List<Vec2> s = new ArrayList<>();
        for (int i = 0; i <= 40; i++) s.add(v(i * 0.5, 4 * Math.sin(i * 0.5 * 0.5)));
        assertEquals(Shape.FREEHAND, DrawnFormation.reconcile(s, 5).shape());
    }

    @Test
    void aFreehandPathIsSmoothedButStillHitsItsEnds() {
        List<Vec2> s = new ArrayList<>();
        for (int i = 0; i <= 40; i++) s.add(v(i * 0.5, 4 * Math.sin(i * 0.5 * 0.5)));
        Result r = DrawnFormation.reconcile(s, 5);
        assertEquals(s.get(0), r.outline().get(0));
        assertEquals(s.get(40), r.outline().get(r.outline().size() - 1));
        assertEquals(s.get(0).distance(r.slots().get(0).at()), 0, 1e-9, "first slot at the first end");
    }

    // --- slot counts ---

    @Test
    void everyShapeGivesOneSlotPerUnitAtAnyCount() {
        List<List<Vec2>> strokes = List.of(
                walk(20, v(0, 0), v(20, 0)), round(21, v(0, 0), 10, 0, 120), round(22, v(0, 0), 8, 0, 355),
                walk(23, v(-8, 8), v(0, 0), v(8, 8)), walk(24, v(0, 0), v(0, 16), v(4, 16), v(4, 0)));
        for (List<Vec2> stroke : strokes) {
            for (int n : new int[] {1, 2, 3, 12, 40}) {
                Result r = DrawnFormation.reconcile(stroke, n);
                assertTrue(r.recognised());
                assertEquals(n, r.slots().size(), r.shape() + " for " + n);
                for (Slot s : r.slots()) assertEquals(1, s.facing().length(), 1e-6);
            }
        }
    }

    @Test
    void oneUnitStandsInTheMiddleOfTheShape() {
        Result line = DrawnFormation.reconcile(walk(25, v(0, 0), v(10, 0)), 1);
        assertEquals(5, line.slots().get(0).at().x(), 0.4);
        Result ring = DrawnFormation.reconcile(round(26, v(3, 3), 6, 0, 355), 1);
        assertEquals(Shape.RING, ring.shape());
        assertEquals(0, ring.slots().get(0).at().distance(v(3, 3)), 0.4, "a ring round a point puts a lone unit on the point");
    }

    @Test
    void noUnitsGivesTheShapeAndNoSlots() {
        for (int n : new int[] {0, -3}) {
            Result r = DrawnFormation.reconcile(walk(27, v(0, 0), v(12, 0)), n);
            assertEquals(Shape.LINE, r.shape());
            assertTrue(r.slots().isEmpty());
            assertEquals(2, r.outline().size());
        }
    }

    // --- bad input ---

    @Test
    void tooFewPointsOrNoLengthIsNotAShape() {
        assertEquals(Shape.NONE, DrawnFormation.reconcile(null, 5).shape());
        assertEquals(Shape.NONE, DrawnFormation.reconcile(List.of(), 5).shape());
        assertEquals(Shape.NONE, DrawnFormation.reconcile(List.of(v(1, 1)), 5).shape(), "a click");
        assertEquals(Shape.NONE, DrawnFormation.reconcile(List.of(v(1, 1), v(9, 9)), 5).shape(), "a flick of two points");
        assertEquals(Shape.NONE, DrawnFormation.reconcile(List.of(v(1, 1), v(1, 1), v(1, 1), v(1, 1)), 5).shape(), "no length at all");
        assertEquals(Shape.NONE, DrawnFormation.reconcile(List.of(v(0, 0), v(0.5, 0), v(1, 0), v(1.5, 0)), 5).shape(), "under two blocks");
        Result none = DrawnFormation.reconcile(List.of(v(1, 1)), 5);
        assertTrue(!none.recognised() && none.slots().isEmpty() && none.outline().isEmpty());
    }

    @Test
    void repeatedAndBrokenSamplesDoNotCount() {
        List<Vec2> s = new ArrayList<>(List.of(v(0, 0), v(0, 0), v(Double.NaN, 3), v(0, 0)));
        s.add(null);
        s.add(v(Double.POSITIVE_INFINITY, 0));
        assertEquals(Shape.NONE, DrawnFormation.reconcile(s, 3).shape(), "one real point is a click");
        s.addAll(walk(28, v(0, 0), v(10, 0)));
        assertEquals(Shape.LINE, DrawnFormation.reconcile(s, 3).shape(), "the rest of the stroke still reads");
    }

    @Test
    void aStrokeIsReadTheSameAtAnyScale() {
        for (double k : new double[] {0.5, 1, 3}) {
            Result r = DrawnFormation.reconcile(walk(29, v(0, 0), v(0, 16 * k), v(4 * k, 16 * k), v(4 * k, 0)), 6);
            assertEquals(Shape.COLUMN, r.shape(), "scale " + k);
        }
        assertEquals(Shape.LINE, DrawnFormation.reconcile(List.of(v(0, 0), v(50, 0.2), v(100, -0.1), v(200, 0)), 4).shape(), "a few far-apart points");
    }

    // --- determinism ---

    @Test
    void theSameStrokeAlwaysGivesTheSameAnswer() {
        List<Vec2> stroke = round(30, v(2, 2), 9, 10, 300);
        Result a = DrawnFormation.reconcile(stroke, 11);
        for (int i = 0; i < 5; i++) assertEquals(a, DrawnFormation.reconcile(new ArrayList<>(stroke), 11));
        Result w = DrawnFormation.reconcile(walk(31, v(-8, 8), v(0, 0), v(8, 8)), 7);
        assertEquals(w, DrawnFormation.reconcile(walk(31, v(-8, 8), v(0, 0), v(8, 8)), 7));
    }

    @Test
    void reconcilingLeavesTheStrokeAlone() {
        List<Vec2> stroke = walk(32, v(0, 0), v(10, 3));
        List<Vec2> before = List.copyOf(stroke);
        DrawnFormation.reconcile(stroke, 4);
        assertEquals(before, stroke);
    }

    // --- assigning units to slots ---

    @Test
    void everyUnitGetsItsOwnSlot() {
        Result r = DrawnFormation.reconcile(walk(40, v(0, 0), v(20, 0)), 6);
        List<Vec2> units = List.of(v(3, 9), v(-4, 2), v(8, -6), v(15, 3), v(1, 1), v(20, 8));
        int[] slot = DrawnFormation.assign(units, r.slots());
        Set<Integer> used = new HashSet<>();
        for (int s : slot) used.add(s);
        assertEquals(6, used.size());
        for (int s : slot) assertTrue(s >= 0 && s < 6);
    }

    @Test
    void unitsTakeTheNearestSlotsSoPathsDoNotCross() {
        List<Slot> slots = List.of(new Slot(v(2, 0), v(0, -1)), new Slot(v(5, 0), v(0, -1)));
        // Nearest pair first would give the second unit slot 0 and the first slot 1 (total 6); swapping gives 4.
        int[] slot = DrawnFormation.assign(List.of(v(0, 0), v(3, 0)), slots);
        assertArrayEquals(new int[] {0, 1}, slot);
    }

    @Test
    void unitsAlreadyInPlaceStayPut() {
        Result r = DrawnFormation.reconcile(walk(41, v(0, 0), v(18, 0)), 4);
        List<Vec2> units = at(r.slots());
        assertArrayEquals(new int[] {0, 1, 2, 3}, DrawnFormation.assign(units, r.slots()));
        List<Vec2> shuffled = List.of(units.get(2), units.get(0), units.get(3), units.get(1));
        assertArrayEquals(new int[] {2, 0, 3, 1}, DrawnFormation.assign(shuffled, r.slots()));
    }

    @Test
    void equalTravelIsBrokenTheSameWayEveryTime() {
        List<Slot> slots = List.of(new Slot(v(-1, 0), v(0, 1)), new Slot(v(1, 0), v(0, 1)));
        List<Vec2> units = List.of(v(0, 0), v(0, 0));
        int[] first = DrawnFormation.assign(units, slots);
        assertArrayEquals(new int[] {0, 1}, first, "ties go to the lower unit and slot");
        for (int i = 0; i < 5; i++) assertArrayEquals(first, DrawnFormation.assign(units, slots));
    }

    @Test
    void aSlotCountThatIsNotTheUnitCountIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> DrawnFormation.assign(List.of(v(0, 0)), List.of()));
        assertEquals(0, DrawnFormation.assign(List.of(), List.of()).length);
    }
}

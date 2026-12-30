package com.cybersicilian.exile.rules.district;

import com.cybersicilian.exile.rules.district.YardPlan.Point;
import com.cybersicilian.exile.rules.work.WorkPriority;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class YardPlanTest {
    private final Districts book = new Districts();
    private static final Point HALL = new Point(0, 0);
    private static final Districts.Ground OPEN = (x, z) -> true;

    private void paint(int x, int z, int side) {
        assertTrue(book.paint(DistrictKind.STOCKPILE, x, z, x + side - 1, z + side - 1, OPEN, 0, 0).isPresent());
    }

    private Optional<Point> pick(Point... served) {
        return YardPlan.choose(book, List.of(served), HALL, 6, 48, (x,z) -> Optional.of(new Point(x,z)));
    }

    @Test void preferTheOrderedDistrictAndStopWhenItsPaintIsPaused() {
        paint(4, 4, 7);
        paint(18, 19, 6);
        int id = book.owner(18, 19).orElseThrow().id;
        assertEquals(new Point(4, 4), pick().orElseThrow());
        assertTrue(book.priority(id, WorkPriority.NORMAL, WorkPriority.FIRST));
        assertEquals(new Point(18, 19), pick().orElseThrow());
        assertTrue(book.priority(id, WorkPriority.FIRST, WorkPriority.OFF));
        assertTrue(pick(new Point(5, 4)).isEmpty());
    }

    @Test void firstRiverbankHasNoFillAndOnlyOneShallowLayerCanBeCut() {
        assertEquals(64, YardPlan.grade(88, 559, 6, 0, (x, z) -> 64).orElseThrow());
        assertTrue(YardPlan.grade(88, 559, 6, 0, (x, z) -> x == 93 ? 65 : 64).isEmpty());
        for (int high = 0; high < 36; high++) {
            int n = high;
            for (int start = 0; start < 36; start++) {
                int shift = start;
                var grade = YardPlan.grade(88, 559, 6, 18, (x, z) ->
                        ((x - 88) * 6 + z - 559 + shift) % 36 < n ? 65 : 64);
                if (high <= 18) assertEquals(64, grade.orElseThrow());
                else assertTrue(grade.isEmpty());
            }
        }
        assertTrue(YardPlan.grade(0, 0, 6, 18, (x, z) -> x < 3 ? 66 : 64).isEmpty());
        assertTrue(YardPlan.grade(0, 0, 6, 18, (x, z) -> x == 0 ? 65 : x == 5 ? 63 : 64).isEmpty());
        assertTrue(YardPlan.grade(0, 0, 6, 18, (x, z) -> x == 0 && z == 0 ? 63 : 64).isEmpty());
        assertTrue(YardPlan.grade(0, 0, 0, 18, (x, z) -> 0).isEmpty());
    }

    @Test void everyCellMustBeMarkedAndCloseEnough() {
        paint(43, -48, 6);
        assertEquals(new Point(43, -48), pick().orElseThrow());
        book.erase(45,-46,45,-46,OPEN);
        paint(-49, 20, 6);
        paint(4, 4, 5);
        assertTrue(pick().isEmpty());
    }

    @Test void roadCrossingsAndAlreadyServedLotsAreSkipped() {
        paint(10, 10, 6);
        paint(-25, -25, 8);
        assertEquals(new Point(-23, -23), pick().orElseThrow());
        Point used = new Point(-21, -21);
        assertEquals(new Point(10, 10), pick(used).orElseThrow());
        book.road(List.of(new int[]{7, 12}, new int[]{20, 12}), 3, OPEN, 0, 0).orElseThrow();
        assertTrue(pick(used).isEmpty());
    }

    @Test void holesInsideLargePaintFailAndBadGroundFallsThroughToAnotherLot() {
        paint(4, 4, 7);
        paint(16, 16, 6);
        assertEquals(new Point(16, 16), YardPlan.choose(book, List.of(), HALL, 6, 48, (x,z) ->
                x < 10 ? Optional.empty() : Optional.of(new Point(x,z))).orElseThrow());
        book.erase(7,7,7,7,OPEN);
        assertEquals(new Point(16, 16), pick().orElseThrow());
    }
}

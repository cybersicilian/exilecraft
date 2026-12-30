package com.cybersicilian.exile.rules.district;

import com.cybersicilian.exile.rules.district.YardPlan.Point;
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

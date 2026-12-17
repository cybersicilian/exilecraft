package com.cybersicilian.exile_legends.reeve;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile_legends.reeve.BoardLayout.Size;
import com.cybersicilian.exile_legends.reeve.BoardLayout.Spot;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class BoardLayoutTest {
    @Test
    void slipsShareAPlaceAndPostersTakeOne() {
        List<Spot> page = BoardLayout.pages(List.of(true, false, false, true), Size.BIG).get(0);
        assertEquals(page.get(1).x(), page.get(2).x(), "the second slip hangs under the first");
        assertTrue(page.get(2).y() >= page.get(1).y() + page.get(1).h());
        assertEquals(page.get(1).x() + BoardLayout.PLACE_W, page.get(3).x(), "the next poster takes the next place");
    }

    @Test
    void everySheetHangsOnceOnTheCorkAndNoneOverlap() {
        List<Boolean> tall = IntStream.range(0, 40).mapToObj(i -> i % 3 == 0).toList();
        for (Size size : Size.values()) {
            List<Integer> seen = new ArrayList<>();
            for (List<Spot> page : BoardLayout.pages(tall, size)) {
                for (Spot a : page) {
                    seen.add(a.index());
                    assertTrue(a.x() >= 0 && a.y() >= 0 && a.x() + a.w() <= size.wide() && a.y() + a.h() <= size.high());
                    for (Spot b : page) {
                        if (a != b) assertTrue(a.x() + a.w() <= b.x() || b.x() + b.w() <= a.x()
                                || a.y() + a.h() <= b.y() || b.y() + b.h() <= a.y(), a + " over " + b);
                    }
                    assertEquals(a, BoardLayout.at(page, a.x() + a.w() / 2, a.y() + a.h() / 2).orElseThrow());
                }
            }
            assertEquals(IntStream.range(0, 40).boxed().toList(), seen);
        }
    }

    @Test
    void whatDoesNotFitTurnsThePage() {
        assertEquals(1, BoardLayout.pages(List.of(), Size.BIG).size());
        assertEquals(1, BoardLayout.pages(Collections.nCopies(8, true), Size.BIG).size());
        assertEquals(2, BoardLayout.pages(Collections.nCopies(9, true), Size.BIG).size());
        assertEquals(1, BoardLayout.pages(Collections.nCopies(16, false), Size.BIG).size());
    }
}

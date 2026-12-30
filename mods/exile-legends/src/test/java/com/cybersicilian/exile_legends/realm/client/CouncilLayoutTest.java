package com.cybersicilian.exile_legends.realm.client;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CouncilLayoutTest {
    @Test void aSmallGuiKeepsTheReviewTextAndButtonsSeparate() {
        for (int w : new int[]{320, 356, 480, 640, 960, 1920}) for (int h = 180; h <= 450; h++) {
            var l = CouncilLayout.fit(w, h);
            assertTrue(l.left() >= 7 && l.right() <= w - 7);
            assertTrue(l.rows() >= 5 && l.body() + l.rowHeight() * l.rows() < l.footer());
            assertTrue(l.footer() + 18 < h && l.detailWidth(false) >= 145);
            for (boolean review : new boolean[]{true, false}) {
                assertEquals(l.right(), l.detailX(review) + l.detailWidth(review));
                assertTrue(l.detailLines(review, 10) >= 7);
                assertTrue(l.detailY(review) + 26 + l.detailLines(review, 10) * 10 < l.footer());
                if (review) assertTrue(l.detailWidth(true) >= 298);
            }
        }
    }

    @Test void everyRowCanBeReachedInBothDirections() {
        for (int count : new int[]{1, 7, 95, 96, 97, 701}) for (int rows : new int[]{5, 6, 10, 15}) {
            int top = 0;
            for (int i = 0; i < count * 2; i++) {
                int focus = i < count ? i : 2 * count - 1 - i;
                top = CouncilLayout.reveal(top, focus, rows, count);
                assertTrue(top >= 0 && top <= focus && focus < top + rows && top <= Math.max(0, count - rows));
            }
        }
    }
}

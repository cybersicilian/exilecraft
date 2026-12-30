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

    @Test void compactLayoutKeepsVisibleDecisionsAndDetailsClearOfButtons() {
        for (int w : new int[]{320, 360, 480, 800, 1067}) for (int h : new int[]{180, 200, 240, 320, 660})
            for (int rows : new int[]{1, 3, 8, 14, 36}) for (int text : new int[]{10, 80, 120, 240, 400}) {
                var full = CouncilLayout.fit(w, h);
                var fit = full.compact(rows, text);
                assertTrue(fit.y() >= 0 && fit.y() + fit.height() <= h && fit.x() >= 0 && fit.x() + fit.width() <= w);
                assertTrue(fit.rows() >= Math.min(rows, full.rows()));
                assertTrue(fit.detailLines(false, 10) > 0 && fit.body() + fit.rows() * fit.rowHeight() <= fit.footer());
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

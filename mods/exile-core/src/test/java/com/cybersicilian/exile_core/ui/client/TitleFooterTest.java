package com.cybersicilian.exile_core.ui.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

class TitleFooterTest {
    @Test
    void standardFooterHasEqualMarginsAndFivePixelsBetweenRows() {
        TitleFooter box = TitleFooter.fit(640, 360, 4, 172, 9);
        assertEquals(1f, box.scale());
        assertEquals(12, box.left());
        assertEquals(14, box.pitch());
        assertEquals(12f, 360 - box.top() - 3 * box.pitch() - 9);
    }

    @Test
    void extraBrandingAndWideLabelsStayClearOfButtonsAndEdges() {
        for (int height = 240; height <= 480; height++) {
            for (int rows = 3; rows <= 5; rows++) {
                for (int width : new int[]{172, 410}) {
                    TitleFooter box = TitleFooter.fit(320, height, rows, width, 9);
                    assertTrue(box.scale() > 0 && box.scale() <= 1);
                    assertTrue(box.left() >= 6);
                    assertTrue(box.top() >= height / 4 + 136 + 4 - 0.001f);
                    assertTrue(box.left() + width * box.scale() <= 320 - box.left() + 0.001f);
                    float bottom = box.top() + ((rows - 1) * box.pitch() + 9) * box.scale();
                    assertEquals(box.left(), height - bottom, 0.001f);
                }
            }
        }
    }
}

package com.cybersicilian.exile_core.compat.client;

import static com.cybersicilian.exile_core.compat.client.SpellPageLayout.*;
import static org.junit.jupiter.api.Assertions.*;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

class SpellPageLayoutTest {
    @Test void thePageUsesTheExistingBookTranslationExactlyOnce() {
        for (int[] size : new int[][] {{320,240}, {427,241}, {480,270}, {640,360}, {960,540}, {1920,1080}}) {
            int w = size[0], h = size[1];
            var b = centered(w, h);
            int x = b.left() + PAGE_X, y = b.top() + PAGE_Y;
            assertEquals(w / 2 + 9, x);
            assertEquals(h / 2 - 77, y);
            assertTrue(x + WIDTH <= w / 2 + 128, "clear slot tabs");
            assertTrue(y + HEIGHT <= b.top() + 145, "clear crafting cells");
            assertTrue(b.top() + b.stripY() > 0, "inside screen");
            assertTrue(b.stripY() + STRIP_HEIGHT <= -3, "clear search");
            assertTrue(b.left() + STRIP_X >= 0 && b.left() + STRIP_X + STRIP_WIDTH < w);
        }
    }

    @Test void aSingleGlyphAnywhereOnTheRightReservesThePage() {
        var b = centered(480, 270);
        for (int r = 0; r < 7; r++) for (int c = 0; c < 7; c++) {
            assertFalse(b.occupiedBy(111 + c * 18, 59 + r * 18, 16, 16));
            assertTrue(b.occupiedBy(245 + c * 18, 59 + r * 18, 16, 16));
        }
        assertFalse(b.occupiedBy(259, 39, 106, 15), "search");
        assertFalse(b.occupiedBy(375, 56, 19, 13), "slot 1");
        assertFalse(b.occupiedBy(248, 186, 22, 20), "sixth glyph in the spell");
        assertFalse(b.occupiedBy(249, 58, 0, 20), "empty widget");
    }

    @Test void everyCellAndTheBindingMapToTheVisibleSlot() {
        var b = centered(480, 270);
        // Button origins recorded from the game's scaled screen, independent of the layout calculation.
        int[] x = {114, 138, 162, 186, 210, 248, 272, 296, 320, 344};
        for (int index = 0; index < x.length; index++) {
            assertEquals(index, b.cellAt(x[index], 186, 0));
            assertEquals(index + 4, b.cellAt(x[index] + 21, 205, 4));
            assertEquals(-1, b.cellAt(x[index] + 22, 190, 0));
            assertEquals(-1, b.cellAt(x[index], 206, 0));
        }
        assertEquals(-1, b.cellAt(240, 197, 0));
    }

    @Test void longDraftsKeepTheFocusedGlyphInBounds() {
        for (int n = 1; n <= 32; n++) {
            assertEquals(Math.max(0, n - 8), start(n, 8, -1));
            for (int i = 0; i < n; i++) {
                int first = start(n, 8, i);
                assertTrue(first >= 0 && first <= i && i < first + 8);
                assertTrue(first + Math.min(n, 8) <= n);
            }
        }
    }

    @Test void deletingTheMiddleGlyphLeavesAHoleUntilTheNextEdit() {
        var b = centered(480, 270);
        var cells = Arrays.asList("Projectile", null, "Harm", null, null, "Amplify");
        assertEquals(0, b.stepAt(125, 196, 0, cells));
        assertEquals(-1, b.stepAt(149, 196, 0, cells));
        assertEquals(1, b.stepAt(173, 196, 0, cells));
        assertEquals(2, b.stepAt(259, 196, 0, cells));
        assertEquals(2, b.stepAt(149, 196, 4, cells));
        assertEquals(-1, b.stepAt(174, 196, 4, cells));
        cells.set(1, "Accelerate");
        assertEquals(2, b.stepAt(173, 196, 0, cells));
    }
}

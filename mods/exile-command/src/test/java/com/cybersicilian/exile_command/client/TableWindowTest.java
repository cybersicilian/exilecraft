package com.cybersicilian.exile_command.client;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TableWindowTest {
    @Test void paletteAndScrollTargetsStayClearOfTheCommandStrip() {
        for (int height : new int[]{180, 220, 240, 270, 360, 720, 1080}) {
            int tray = TableWindow.trayTop(height, 20, 3);
            assertTrue(tray + 26 < height - TableWindow.STRIP);
            for (int count : new int[]{0, 1, 8, 10, 12, 256}) {
                var table = TableWindow.aboveTray(count, tray, 40, 11);
                assertTrue(40 + (1 + table.rows()) * 11 + 2 < tray - 16);
                int first = table.clamp(Integer.MAX_VALUE);
                assertEquals(-1, table.hit(first, 50.9, 51, 11));
                assertEquals(-1, table.hit(first, 51 + 11 * table.rows(), 51, 11));
                if (count == 0) assertEquals(-1, table.hit(first, 51, 51, 11));
                else {
                    assertEquals(first, table.hit(first, 51, 51, 11));
                    assertEquals(count - 1, table.hit(first, 50.99 + table.rows() * 11, 51, 11));
                }
            }
        }
    }

    @Test void rowsMatchClicksAtCompactAndWideScales() {
        for (int height : new int[] {180, 220, 270, 360, 720, 1080}) {
            for (int count : new int[] {0, 1, 11, 24, 25, 64, 128, 141, 256}) {
                var view = TableWindow.aboveTools(count, height, 34 + 10 + 36, 18, 11);
                var town = TableWindow.aboveTools(count, height, 34 + 10 + 22 + 16 + 16 + 4, 16, 11);
                assertTrue(102 + 16 * town.rows() <= height - TableWindow.STRIP);
                assertTrue(town.rows() >= Math.min(count, 3));
                assertTrue(view.rows() >= 1 && view.rows() <= 11);
                assertTrue(34 + 10 + 18 * (view.rows() + 2) <= height - TableWindow.STRIP);
                int first = 0;
                assertEquals(-1, view.hit(first, 56.9, 57, 18));
                assertEquals(-1, view.hit(first, 57 + 18 * view.rows(), 57, 18));
                if (count == 0) assertEquals(-1, view.hit(0, 57, 57, 18));
                for (int i = 0; i < count; i++) {
                    first = view.reveal(first, i);
                    int y = 57 + (i - first) * 18;
                    assertEquals(i, view.hit(first, y, 57, 18));
                    assertEquals(i, view.hit(first, y + 17.99, 57, 18));
                }
                assertEquals(view.clamp(Integer.MAX_VALUE), first);
                assertEquals(0, view.reveal(first, 0));
            }
        }
    }
}

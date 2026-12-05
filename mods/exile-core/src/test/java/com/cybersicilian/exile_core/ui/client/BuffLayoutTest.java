package com.cybersicilian.exile_core.ui.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile_core.ui.client.BuffLayout.Panel;
import org.junit.jupiter.api.Test;

class BuffLayoutTest {
    /** Vanilla's inventory on 1920x1080 at GUI scale 3, the nearby sheet on its right, the purse on its left. */
    private static final Panel VANILLA = new Panel(232, 97, 176, 166);

    private static BuffLayout vanilla(int n) { return BuffLayout.of(n, VANILLA, 204, 515, 640, 360); }

    @Test
    void aRowHangsUnderThePanelCentred() {
        BuffLayout at = vanilla(3);
        assertEquals(1, at.rows());
        assertEquals(97 + 166 + BuffLayout.GAP, at.y());
        assertEquals(232 + 88, at.x() + at.width() / 2);
    }

    @Test
    void manyBuffsWrapUnderThePanelNoWiderThanIt() {
        BuffLayout at = vanilla(12);
        assertEquals(12, at.cells());
        assertEquals(2, at.rows());
        assertTrue(at.width() <= 176);
        assertTrue(at.y() + at.height() <= 360 - BuffLayout.FOOT);
    }

    @Test
    void aTallInventoryPutsThemInAColumnOnTheRight() {
        BuffLayout at = BuffLayout.of(5, new Panel(150, 8, 176, 254), 80, 373, 480, 270);   // 254 tall at GUI scale 4
        assertEquals(373 + BuffLayout.GAP, at.x());
        assertEquals(8, at.y());
        assertEquals(5, at.rows());
    }

    @Test
    void withNoRoomOnTheRightTheyGoLeft() {
        BuffLayout at = BuffLayout.of(5, new Panel(150, 8, 176, 254), 80, 470, 480, 270);
        assertEquals(80 - BuffLayout.GAP, at.x() + at.width());
    }

    @Test
    void whatHasNoRoomIsCountedInTheLastCell() {
        BuffLayout at = BuffLayout.of(40, new Panel(60, 8, 176, 254), 20, 300, 330, 270);
        assertTrue(at.cells() > 0 && at.cells() < 40);
        assertEquals(at.cells() - 1, at.cellAt(at.cellX(at.cells() - 1) + 1, at.cellY(at.cells() - 1) + 1));
    }

    @Test
    void noTrayWithNothingToShowOrNoRoom() {
        assertNull(vanilla(0));
        assertNull(BuffLayout.of(3, new Panel(5, 2, 176, 254), 5, 190, 190, 258));
    }

    @Test
    void pointsFindTheirCell() {
        BuffLayout at = vanilla(3);
        assertEquals(0, at.cellAt(at.cellX(0), at.cellY(0)));
        assertEquals(2, at.cellAt(at.cellX(2) + BuffLayout.CELL_W - 1, at.cellY(2) + BuffLayout.CELL_H - 1));
        assertEquals(-1, at.cellAt(at.x(), at.y()));
        assertEquals(-1, at.cellAt(at.x() + at.width(), at.y() + BuffLayout.PAD));
    }

    @Test
    void timeKeepsToThreeCharacters() {
        assertEquals("59s", BuffLayout.time(59 * 20, 20));
        assertEquals("1m", BuffLayout.time(60 * 20, 20));
        assertEquals("59m", BuffLayout.time(3599 * 20, 20));
        assertEquals("1h", BuffLayout.time(3600 * 20, 20));
        assertEquals("99h", BuffLayout.time(99 * 3600 * 20, 20));
        assertEquals("4d", BuffLayout.time(100 * 3600 * 20, 20));
    }
}

package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile.rules.work.job.WorkPlan;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TownGridTest {
    @Test void hitEveryVisibleCellIncludingTheLastPixelAtEachScale() {
        assertEquals(WorkPlan.Work.values().length, TownGrid.TASKS);
        for (int screen = 320; screen <= 1920; screen++) {
            var g = TownGrid.fit(screen);
            assertTrue(g.left(screen) >= 0 && g.left(screen) + g.outer() <= screen);
            assertTrue(g.activity() >= 50 && g.mood() - g.activity() >= 42);
            assertTrue(g.locate() - g.reason() >= 33);
            for (int i = 0; i < 8; i++) {
                assertEquals(i, g.tabAt(g.tab(i, 8), 8));
                assertEquals(i, g.tabAt(g.tab(i + 1, 8) - 1, 8));
            }
            for (int i = 0; i < TownGrid.TASKS; i++) {
                assertEquals(i, g.dutyAt(g.duty(i)));
                assertEquals(i, g.dutyAt(g.duty(i + 1) - 1));
            }
            assertEquals(-1, g.dutyAt(g.duty(0) - 1));
            assertEquals(-1, g.dutyAt(g.end()));
            int n = DistrictKind.values().length;
            for (int i = 0; i < n; i++) {
                assertEquals(i, g.iconAt(g.iconLeft(i, n), n));
                assertEquals(i, g.iconAt(g.iconLeft(i, n) + 20, n));
            }
        }
    }

    @Test void keyboardTargetsLeaveRoomForTheCommandStrip() {
        int fixed = TownGrid.TOP + TownGrid.HEAD + TownGrid.TABS + 2 * TownGrid.PAD + 4 + TownGrid.ROW + TownGrid.DETAILS;
        for (int h = 180; h <= 1080; h++) {
            var view = TableWindow.aboveTools(48, h, fixed, TownGrid.ROW, 16);
            assertTrue(fixed + view.rows() * TownGrid.ROW <= h - TableWindow.STRIP);
            assertEquals(47, view.reveal(0, 47) + view.rows() - 1);
        }
    }
}

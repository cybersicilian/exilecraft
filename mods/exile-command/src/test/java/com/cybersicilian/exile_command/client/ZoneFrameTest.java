package com.cybersicilian.exile_command.client;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.district.Cells;
import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile_command.logic.BirdsEye;
import java.util.List;
import org.junit.jupiter.api.Test;

class ZoneFrameTest {
    private static ZoneShape plot(int x0, int z0, int dx, int dz) {
        Cells cells = new Cells();
        for (int x = x0; x < x0 + dx; x++) for (int z = z0; z < z0 + dz; z++) cells.add(x, z);
        return ZoneShape.of(cells, DistrictKind.WOODLOT, 1, List.of());
    }

    @Test void theTownFitsOnTheMapSideAtTheNormalCameraAngle() {
        // Opposite outer limits from the Alderwick eight-plot layout.
        var plots = List.of(plot(54, 517, 21, 26), plot(105, 529, 19, 31), plot(98, 579, 13, 10));
        for (int width : new int[] {640, 854, 1067, 1280, 1920}) {
            int h = width * 9 / 16;
            double fov = 1 / Math.tan(Math.toRadians(70) / 2);
            var shot = ZoneFrame.fit(plots, width, h, fov);
            assertNotNull(shot);
            assertEquals(180F, shot.yaw());
            assertEquals(BirdsEye.MAX_PITCH, shot.pitch());
            assertEquals(shot.lift(), BirdsEye.clampLift(shot.lift()));
            double k = h * fov / (2 * shot.lift());
            for (var shape : plots) for (var side : shape.sides()) {
                double x = width / 2.0 + (side.x() - shot.x()) * k;
                double z = h / 2.0 + (side.z() - shot.z()) * k;
                assertTrue(x >= 0 && x < TownGrid.fit(width).left(width));
                assertTrue(z >= ZoneFrame.TOP && z <= h - ZoneFrame.BOTTOM);
            }
        }
    }

    @Test void locateRemainsOnTheMapWithANarrowOrWideLedger() {
        var site = plot(-96, -810, 25, 18);
        for (int w = 320; w <= 1920; w += 8) for (int angle : new int[]{50, 70, 100}) {
            int h = w * 9 / 16;
            double fov = 1 / Math.tan(Math.toRadians(angle / 2.0));
            var s = ZoneFrame.fit(List.of(site), w, h, fov);
            double k = h * fov / (2 * s.lift());
            double x = w / 2.0 + (-83.5 - s.x()) * k;
            double y = h / 2.0 + (-801 - s.z()) * k;
            int available = ZoneFrame.compact(w) ? w : TownGrid.fit(w).left(w);
            assertEquals(available / 2.0, x, 1e-6);
            assertTrue(y > ZoneFrame.TOP + TownGrid.ROW && y < h - ZoneFrame.BOTTOM);
        }
        assertTrue(ZoneFrame.compact(320));
        assertFalse(ZoneFrame.compact(1067));
    }

    @Test void emptyOrOversizedMapsRespectCameraBounds() {
        assertNull(ZoneFrame.fit(List.of(), 320, 180, 1));
        var huge = ZoneFrame.fit(List.of(plot(-300, -300, 2, 2), plot(300, 300, 1, 1)), 320, 180, 2);
        assertEquals(BirdsEye.MAX_LIFT, huge.lift());
        var focus = BirdsEye.pan(huge.x(), huge.z(), huge.yaw(), 0, 0, 200, -300, 80);
        assertEquals(80, Math.hypot(focus[0] - 200, focus[1] + 300), 1e-6);
    }
}

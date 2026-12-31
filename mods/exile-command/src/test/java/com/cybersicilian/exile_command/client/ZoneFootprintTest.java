package com.cybersicilian.exile_command.client;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.district.Cells;
import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile_command.logic.BirdsEye;
import java.util.List;
import org.junit.jupiter.api.Test;

final class ZoneFootprintTest {
    private static final ZoneMesh.Quads DISCARD = (x, y, u, v, a, b, c, d, color) -> {};

    private static Cells rect(int x0, int z0, int x1, int z1) {
        var cells = new Cells();
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) cells.add(x, z);
        return cells;
    }

    @Test void isolatedBranchesAndPitsCannotLiftOrSinkTheWholeBoundary() {
        var tree = new ZoneRelief((x, z) -> x >= 67 && x <= 69 && z >= 539 && z <= 541 ? 74 : 66);
        var pit = new ZoneRelief((x, z) -> x == 83 && z == 550 ? 57 : 65);
        for (int x = 65; x < 72; x++) for (int z = 537; z < 544; z++) {
            assertEquals(66, tree.at(x, z), .7);
        }
        assertEquals(65, pit.at(83, 550), .7);
        assertEquals(68, new ZoneRelief((x,z) -> 68).at(0, 0));
        assertTrue(Double.isNaN(new ZoneRelief((x,z) -> ZoneRelief.UNKNOWN).at(0, 0)));
        var coast = new ZoneRelief((x,z) -> x < 0 ? ZoneRelief.UNKNOWN : 67);
        assertEquals(67, coast.at(0, 0));
        assertTrue(Double.isNaN(coast.at(-1, 0)));
        var hill = new ZoneRelief((x,z) -> 73 + x);
        for (int x = -10; x < 10; x++)
            assertEquals(1, hill.at(x, 0) - hill.at(x - 1, 0), .01);
    }

    @Test void captionUsesRealExposedCellsEvenWithTheCentreCoveredOrOffScreen() {
        var plot = ZoneShape.of(rect(-22, 0, 24, 10), DistrictKind.WOODLOT, 1, List.of());
        for (int shift : new int[]{-130, 12, 190, 310}) {
            var mesh = new ZoneMesh(300, 180, (x,z) -> new ZoneMesh.Point(shift + 8*x, 25 + 8*z), DISCARD);
            var space = new MapCaptions(300, 180);
            space.reserve(160, 0, 140, 180);
            space.reserve(0, 0, 300, 31);
            mesh.add(plot, true, false, false);
            mesh.finish();
            var pin = mesh.pin(plot, space);
            assertNotNull(pin);
            assertTrue(space.exposed(pin.x(), pin.y(), 2));
            assertTrue(plot.cells().contains(Math.floorDiv(pin.x()-shift,8), Math.floorDiv(pin.y()-25,8)));
            space.reserve(0, 0, 160, 180);
            assertNull(mesh.pin(plot, space));
        }
    }

    @Test void noLabelInAHoleOrOnUnprojectedLand() {
        var cells = rect(2, 2, 14, 14);
        rect(4, 4, 12, 12).forEach(cells::remove);
        var plot = ZoneShape.of(cells, DistrictKind.MINE, 1, List.of());
        var space = new MapCaptions(300, 300);
        var mesh = new ZoneMesh(300, 300, (x,z) -> new ZoneMesh.Point(10*x, 10*z), DISCARD);
        mesh.add(plot, false, false, false);
        var pin = mesh.pin(plot, space);
        assertNotNull(pin);
        assertTrue(cells.contains(pin.x()/10, pin.y()/10));
        var dark = new ZoneMesh(300, 300, (x,z) -> null, DISCARD);
        dark.add(plot, false, false, false);
        assertNull(dark.pin(plot, space));
    }

    @Test void adjoiningZonesKeepIndependentVisibleAnchorsThroughTiltAndRotation() {
        var nw = ZoneShape.of(rect(54,517,74,542), DistrictKind.WOODLOT, 8, List.of());
        var central = ZoneShape.of(rect(63,543,80,558), DistrictKind.WOODLOT, 6, List.of(nw));
        var pit = ZoneShape.of(rect(75,526,85,534), DistrictKind.MINE, 4, List.of(nw,central));
        for (int yaw = 0; yaw < 360; yaw += 15) for (int tilt : new int[]{35, 60, 89}) {
            var eye = BirdsEye.camera(73, 65, 538, yaw, tilt, 48);
            var look = BirdsEye.look(yaw, tilt);
            double a = Math.toRadians(yaw), b = Math.toRadians(tilt);
            var mesh = new ZoneMesh(920, 420, (x,z)-> {
                double u = x-eye[0], v = 65-eye[1], w = z-eye[2];
                double k = 300 / (u * look[0] + v * look[1] + w * look[2]);
                return new ZoneMesh.Point(223 - k*(u*Math.cos(a)+w*Math.sin(a)),
                        210+k*((u*Math.sin(a)-w*Math.cos(a))*Math.sin(b)-v*Math.cos(b)));
            }, DISCARD);
            var space = new MapCaptions(920,420);
            space.reserve(452,0,468,420);
            for (var plot : List.of(nw,central,pit)) mesh.add(plot, plot==nw, false, false);
            mesh.finish();
            for (var plot : List.of(nw,central,pit)) {
                var pin = mesh.pin(plot, space);
                assertNotNull(pin, "camera " + yaw + " " + tilt);
                assertTrue(space.at(pin.x(),pin.y(),30,16).isPresent());
            }
        }
    }

    @Test void aCaptionCannotTakeAProjectedTileOrAnAdjacentMine() {
        var a = ZoneShape.of(rect(1, 1, 11, 10), DistrictKind.WOODLOT, 8, List.of());
        var b = ZoneShape.of(rect(12, 1, 18, 10), DistrictKind.MINE, 4, List.of(a));
        var mesh = new ZoneMesh(270, 180, (x,z) -> new ZoneMesh.Point(10*x, 10*z), DISCARD);
        mesh.add(a, false, false, false);
        mesh.add(b, false, false, false);
        var space = new MapCaptions(270, 180);
        assertTrue(mesh.clearFor(a, new MapCaptions.Bounds(22, 26, 64, 16)));
        assertFalse(mesh.clearFor(a, new MapCaptions.Bounds(108, 20, 30, 16)));
        assertTrue(space.centred(115, 44, 30, 16, box -> mesh.clearFor(a, box)).isEmpty());
        var shifted = space.at(115, 44, 30, 16, box -> mesh.clearFor(a, box)).orElseThrow();
        assertTrue(shifted.x() + shifted.w() < 120);
        assertFalse(mesh.clearFor(b, shifted));
        assertTrue(space.centred(145, 44, 30, 16, box -> mesh.clearFor(b, box)).isPresent());
    }
}

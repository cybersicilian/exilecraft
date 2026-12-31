package com.cybersicilian.exile_command.client;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.district.Cells;
import com.cybersicilian.exile.rules.district.DistrictKind;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import org.junit.jupiter.api.Test;

class ZoneMeshTest {
    private static Cells box(int x0, int z0, int x1, int z1) {
        var c = new Cells();
        for (int i = x0; i <= x1; i++) for (int j = z0; j <= z1; j++) c.add(i, j);
        return c;
    }

    private record Quad(double ax, double ay, double bx, double by, double cx, double cy, double dx, double dy, int tint) {
        boolean at(double x, double y) {
            return inside(ax, ay, bx, by, x, y) && inside(bx, by, cx, cy, x, y)
                    && inside(cx, cy, dx, dy, x, y) && inside(dx, dy, ax, ay, x, y);
        }
        private static boolean inside(double x0, double y0, double x1, double y1, double x, double y) {
            return (x1 - x0) * (y - y0) <= (x - x0) * (y1 - y0);
        }
    }

    private static final class Frame implements ZoneMesh.Quads {
        final List<Quad> quads = new ArrayList<>();
        @Override public void put(double a, double b, double c, double d, double e, double f, double g, double h, int color) {
            quads.add(new Quad(a, b, c, d, e, f, g, h, color));
        }
        int at(double x, double z) {
            for (var q : quads.reversed()) if (q.at(x, z)) return q.tint;
            return 0;
        }
    }

    @Test void bothSidesOfAlderwickSeamsSurviveReorderingAndZoom() {
        var nw = ZoneShape.of(box(54, 517, 74, 542), DistrictKind.WOODLOT, 8, List.of());
        var central = ZoneShape.of(box(63, 543, 80, 558), DistrictKind.WOODLOT, 6, List.of(nw));
        var pit = ZoneShape.of(box(75, 526, 85, 534), DistrictKind.MINE, 4, List.of(nw, central));
        assertEquals(12, nw.sides().stream().filter(e -> e.faces(central.cells())).count());
        assertEquals(9, nw.sides().stream().filter(e -> e.faces(pit.cells())).count());
        assertNotEquals(nw.mark().shape(), central.mark().shape());
        assertNotEquals(nw.mark().color(), central.mark().color());
        for (int scale : new int[]{3, 6, 15}) for (boolean reverse : new boolean[]{true, false}) {
            var f = new Frame();
            var used = new HashSet<String>();
            var mesh = new ZoneMesh(800, 800, (x, z) -> {
                assertTrue(used.add(x + "," + z), "shared corners must be sampled just once");
                return new ZoneMesh.Point((x - 50) * scale, (z - 510) * scale);
            }, f);
            var plots = List.of(nw, central, pit);
            for (var p : reverse ? plots.reversed() : plots) mesh.add(p, false, false, false);
            mesh.finish();
            for (int x = 64; x <= 73; x++) {
                double px = (x - 50 + 0.5) * scale, py = 33 * scale;
                assertEquals(nw.mark().color(), f.at(px, py - 1.3));
                assertEquals(ZoneMark.INK, f.at(px, py));
                assertEquals(central.mark().color(), f.at(px, py + 1.3));
            }
            for (int z = 527; z <= 533; z++) {
                double px = 25 * scale, py = (z - 510 + 0.5) * scale;
                assertEquals(nw.mark().color(), f.at(px - 1.3, py));
                assertEquals(ZoneMark.INK, f.at(px, py));
                assertEquals(pit.mark().color(), f.at(px + 1.3, py));
            }
        }
    }

    @Test void holesAndIslandsNeverClaimAnUnownedMiddle() {
        var cells = box(-3, -3, 3, 3);
        box(-1, -1, 1, 1).forEach(cells::remove);
        var ring = ZoneShape.of(cells, DistrictKind.FIELD, 1, List.of());
        assertEquals(40, ring.sides().size());
        assertTrue(cells.contains(ring.anchor()[0], ring.anchor()[1]));
        var f = new Frame();
        var mesh = new ZoneMesh(200, 200, (x, z) -> new ZoneMesh.Point(80 + x * 12, 80 + z * 12), f);
        mesh.add(ring, true, false, false);
        mesh.finish();
        assertEquals(0, f.at(86, 86));
        assertEquals(73, f.at(110, 110) >>> 24);
        var islands = box(-35, 0, -35, 0);
        islands.add(35, 0);
        var twin = ZoneShape.of(islands, DistrictKind.STOCKPILE, 2, List.of());
        assertEquals(8, twin.sides().size());
        assertTrue(islands.contains(twin.anchor()[0], twin.anchor()[1]));
    }

    @Test void sealsDifferByShapeWithoutRelyingOnHueOrJobRank() {
        var shapes = new HashSet<String>();
        for (int id = 1; id <= 6; id++) {
            var mark = ZoneMark.choose(DistrictKind.WOODLOT, id, 0);
            int[] pixels = new int[81];
            mark.draw((x, y, r, b, tint) -> {
                for (int i = x; i < r; i++) for (int j = y; j < b; j++) pixels[j * 9 + i] = tint == ZoneMark.INK ? 1 : 2;
            }, 4, 4);
            assertTrue(shapes.add(java.util.Arrays.toString(pixels)));
            assertTrue(java.util.Arrays.stream(pixels).allMatch(p -> p != 0));
        }
        var first = ZoneShape.of(box(0, 1, 5, 1), DistrictKind.WOODLOT, 1, List.of());
        var next = ZoneShape.of(box(0, 0, 5, 0), DistrictKind.WOODLOT, 7, List.of(first));
        assertNotEquals(first.mark().shape(), next.mark().shape());
    }

    private static double light(int c) {
        double n = (c & 255) / 255.0;
        return n <= 0.04045 ? n / 12.92 : Math.pow((n + 0.055) / 1.055, 2.4);
    }

    private static double luma(int c) { return 0.2126 * light(c >> 16) + 0.7152 * light(c >> 8) + 0.0722 * light(c); }

    @Test void everyKindHasAHighContrastEdgeEvenAgainstTheSameHue() {
        for (DistrictKind k : DistrictKind.values()) for (int id = 1; id <= 6; id++) {
            int c = ZoneMark.choose(k, id, 0).color();
            assertTrue((luma(c) + .05) / (luma(ZoneMark.INK) + .05) > 6, k.id());
        }
    }

    @Test void focusedBorderIsContinuousAcrossBlockJoins() {
        var f = new Frame();
        var mesh = new ZoneMesh(300, 200, (x, z) -> new ZoneMesh.Point(x * 9.75, z * 9.75), f);
        var p = ZoneShape.of(box(1, 1, 27, 12), DistrictKind.WOODLOT, 3, List.of());
        mesh.add(p, true, false, false);
        mesh.finish();
        for (int i = 16; i < 265; i++) assertEquals(0xFFFFFADE, f.at(i + 0.5, 12.3));
    }

    @Test void pausedIsDashedAndFocusedAddsASecondRail() {
        var plot = ZoneShape.of(box(0, 0, 0, 0), DistrictKind.MINE, 3, List.of());
        for (boolean focus : new boolean[]{false, true}) for (boolean paused : new boolean[]{false, true}) {
            var f = new Frame();
            var mesh = new ZoneMesh(100, 100, (x, z) -> new ZoneMesh.Point(10 + x * 72, 10 + z * 72), f);
            mesh.add(plot, focus, paused, false);
            mesh.finish();
            assertEquals(plot.mark().color(), f.at(32.5, 11.1));
            assertEquals(paused ? ZoneMark.INK : plot.mark().color(), f.at(37, 11.1));
            assertEquals(focus, f.at(32.5, 12.5) == 0xFFFFFADE);
        }
    }

    @Test void noTrianglesToTheOriginWhenBehindCameraOrUnloaded() {
        var plot = ZoneShape.of(box(-3, 0, 0, 0), DistrictKind.ROAD, 1, List.of());
        var f = new Frame();
        var mesh = new ZoneMesh(90, 40, (x, z) -> x < 0 ? null : new ZoneMesh.Point(Double.NaN, z), f);
        mesh.add(plot, true, true, false);
        mesh.finish();
        assertNull(mesh.centre(0, 0));
        assertTrue(f.quads.isEmpty());
    }
}

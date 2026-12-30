package com.cybersicilian.exile_command.client;

import static com.cybersicilian.exile.rules.district.DistrictKind.*;
import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.district.Cells;
import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile.rules.district.Districts;
import com.cybersicilian.exile_command.logic.BirdsEye;
import com.cybersicilian.exile_command.logic.Territory;
import com.cybersicilian.exile_command.post.Zoning;
import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class ZoneDraftTest {
    private record Plot(DistrictKind kind, Cells cells) implements ZoneDraft.Area {}
    private static List<Plot> seen(Districts d) {
        return d.all().stream().map(p -> new Plot(p.kind, p.cells)).toList();
    }

    private static final Districts.Ground ALL = (x, z) -> true;

    @Test void alderwickWithOneVisibleEndClipsTheTwoFarWoodlotsButPreservesBothJoins() {
        var eye = new Vec3(84.5, 65.62, 564.5);
        var land = Zoning.ground(new Territory(84, 563, 96), eye, 48);
        Districts d = new Districts();
        DistrictKind[] use = {STOCKPILE, STOCKPILE, FIELD, MINE, MINE, WOODLOT, WOODLOT, WOODLOT};
        int[][] plan = {{4,-6,18,2,135}, {14,16,26,25,130}, {-5,15,6,24,120}, {-9,-37,1,-29,99},
                {11,-26,19,-17,90}, {-21,-20,-4,-5,288}, {21,-34,39,-4,560}, {-30,-46,-10,-21,453}};
        int total = 0, lost = 0;
        for (int i = 0; i < plan.length; i++) {
            int[] p = plan[i];
            int x = 84 + p[0], z = 563 + p[1], x1 = 84 + p[2], z1 = 563 + p[3];
            var mask = ZoneDraft.trace(x, z, x1, z1, use[i], false, true, land, seen(d));
            assertEquals(p[4], mask.count());
            assertFalse(mask.joins());
            assertTrue(mask.overlaps().isEmpty());
            assertEquals(i >= 6, mask.clipped());
            assertEquals(mask.excluded().cells().size(), mask.distant());
            assertFalse(mask.limited());
            assertEquals(i == 6 ? 29 : i == 7 ? 93 : 0, mask.excluded().cells().size());
            total += mask.count();
            lost += mask.excluded().cells().size();
            var zone = d.paint(use[i], x, z, x1, z1, land, 84, 563).orElseThrow();
            assertEquals(mask.count(), zone.cells.size());
            mask.included().cells().forEach((a, b) -> assertTrue(zone.cells.contains(a, b)));
            mask.excluded().cells().forEach((a, b) -> assertFalse(zone.cells.contains(a, b)));
        }
        assertEquals(1875, total);
        assertEquals(122, lost);
        assertEquals(8, d.all().size());
        for (int x = 63; x <= 74; x++) {
            assertSame(d.all().get(7), d.owner(x, 542).orElseThrow());
            assertSame(d.all().get(5), d.owner(x, 543).orElseThrow());
        }
        for (int z = 526; z <= 534; z++) {
            assertSame(d.all().get(7), d.owner(74, z).orElseThrow());
            assertSame(d.all().get(3), d.owner(75, z).orElseThrow());
        }
    }

    @Test void sameUseCanMergeButAnotherUseIsProtectedEvenUnderARoad() {
        Districts d = new Districts();
        var road = d.road(List.of(new int[]{0, 0}, new int[]{8, 0}), 3, ALL, 0, 0).orElseThrow();
        var pit = d.paint(MINE, 3, 0, 5, 1, ALL, 0, 0).orElseThrow();
        var a = d.paint(FIELD, 0, 0, 1, 1, ALL, 0, 0).orElseThrow();
        var b = d.paint(FIELD, 7, 0, 8, 1, ALL, 0, 0).orElseThrow();
        long[] before = road.cells.pack();
        var mask = ZoneDraft.trace(8, 1, 0, 0, FIELD, false, true, ALL, seen(d));
        assertEquals(12, mask.count());
        assertTrue(mask.joins());
        assertEquals(List.of(a.cells, b.cells), mask.overlaps());
        assertEquals(6, mask.excluded().cells().size());
        assertEquals(0, mask.distant());
        assertEquals(4, d.all().size());
        assertEquals(4, a.cells.size());
        assertEquals(4, b.cells.size());
        var merged = d.paint(FIELD, 8, 1, 0, 0, ALL, 0, 0).orElseThrow();
        assertEquals(3, d.all().size());
        assertEquals(mask.count(), merged.cells.size());
        mask.included().cells().forEach((x, z) -> assertTrue(merged.cells.contains(x, z)));
        mask.excluded().cells().forEach((x, z) -> assertTrue(pit.cells.contains(x, z)));
        assertArrayEquals(before, road.cells.pack());
    }

    @Test void aSharedEdgeJoinsOnlyWhenTheBrushCanReachBothInteriors() {
        Districts d = new Districts();
        var left = d.paint(WOODLOT, 63, 536, 74, 542, ALL, 84, 563).orElseThrow();
        d.paint(WOODLOT, 63, 543, 79, 552, ALL, 84, 563).orElseThrow();
        var from = seen(d);
        var only = ZoneDraft.trace(65, 542, 68, 543, WOODLOT, false, true, (x, z) -> z == 542, from);
        assertFalse(only.joins());
        assertEquals(1, only.overlaps().size());
        assertFalse(ZoneDraft.trace(65, 542, 68, 543, WOODLOT, false, false, ALL, from).joins());
        assertFalse(ZoneDraft.trace(65, 542, 68, 543, WOODLOT, true, true, ALL, from).joins());
        var across = ZoneDraft.trace(68, 543, 65, 542, WOODLOT, false, true, ALL, from);
        assertTrue(across.joins());
        assertEquals(2, across.overlaps().size());
        assertEquals(2, d.all().size());
        var result = d.paint(WOODLOT, 68, 543, 65, 542, ALL, 84, 563).orElseThrow();
        assertSame(left, result);
        assertSame(left.cells, across.overlaps().getFirst());
        assertEquals(1, d.all().size());
    }

    @Test void erasingCountsOccupiedGroundOnceEvenWhenTheRoadAlsoGoes() {
        Districts d = new Districts();
        d.road(List.of(new int[]{0, 0}), 3, ALL, 0, 0).orElseThrow();
        d.paint(FIELD, 0, 0, 1, 1, ALL, 0, 0).orElseThrow();
        var erase = ZoneDraft.trace(2, 2, -2, -2, MINE, true, true, ALL, seen(d));
        assertEquals(9, erase.count());
        assertFalse(erase.joins());
        assertEquals(16, erase.excluded().cells().size());
        assertEquals(2, d.all().size());
        assertEquals(13, d.erase(2, 2, -2, -2, ALL));
        assertTrue(d.all().isEmpty());
        assertEquals(0, ZoneDraft.trace(0, 0, 1, 1, ROAD, true, true, ALL, seen(d)).count());
    }

    @Test void evenOneExcludedCellKeepsItsHatchAtEveryGridOffset() {
        for (int x = 0; x < 4; x++) {
            var draft = ZoneDraft.trace(x, 1, x, 1, FIELD, false, false, ALL, List.of());
            int[] n = {0};
            var mesh = new ZoneMesh(300, 180, (a, b) -> new ZoneMesh.Point(20 + a * 10, 20 + b * 10),
                    (a, b, c, d, e, f, g, h, color) -> n[0]++);
            mesh.hatch(draft.excluded());
            assertEquals(2, n[0]);
        }
    }

    @Test void aHiddenPairNeverSuggestsThatClearTerrainIsPaintable() {
        var hidden = ZoneDraft.trace(0, 0, 2, 4, FIELD, false, false, ALL, List.of());
        assertFalse(hidden.sight());
        assertEquals(0, hidden.count());
        assertEquals(15, hidden.excluded().cells().size());
        assertTrue(hidden.clipped());
        var point = ZoneDraft.trace(0, 0, 0, 0, FIELD, false, true, ALL, List.of());
        assertEquals(1, point.count());
        assertFalse(point.clipped());
    }

    @Test void territoryAndRangeAreIndependentAndBrushLimitMatchesTheServerInReverse() {
        var land = Zoning.ground(new Territory(0, 0, 3), new Vec3(2.5, 70, 0.5), 3);
        var small = ZoneDraft.trace(-4, 0, 6, 0, MINE, false, true, land, List.of());
        assertEquals(5, small.count());
        assertTrue(small.included().cells().contains(-1, 0));
        assertTrue(small.included().cells().contains(3, 0));
        assertFalse(small.included().cells().contains(4, 0));
        assertFalse(small.included().cells().contains(-2, 0));
        var large = ZoneDraft.trace(50, 100, -80, -45, MINE, false, true, ALL, List.of());
        var region = new Districts().paint(MINE, 50, 100, -80, -45, ALL, 0, 0).orElseThrow();
        assertTrue(large.limited());
        assertEquals(131L * 146L, large.total());
        assertEquals(Districts.MAX_SIDE * Districts.MAX_SIDE, large.count());
        region.cells.forEach((x, z) -> assertTrue(large.included().cells().contains(x, z)));
    }

    @Test void tallCameraCanPickTheGroundWithoutMovingTheEyeOrGrantingMoreReach() {
        var eye = new Vec3(84.5, 65.62, 564.5);
        var land = Zoning.ground(Territory.EVERYWHERE, eye, 48);
        var target = new Vec3(132.5, 64, 564.5);
        var camera = new Vec3(72, 64 + BirdsEye.MAX_LIFT, 541);
        assertTrue(camera.distanceTo(target) > 48 + 16);
        assertTrue(camera.distanceTo(target) < ZoneDraft.depth(48, camera.distanceTo(eye)));
        assertEquals(64.0, ZoneDraft.depth(48, 4));
        assertTrue(land.allows(132, 564));
        assertFalse(land.allows(133, 564));
    }

    @Test void anotherPassReusesCornersAndDoesNotRedrawOldEdges() {
        int[] counts = {0, 0};
        var mesh = new ZoneMesh(320, 180, (x, z) -> {
            counts[0]++;
            return new ZoneMesh.Point(20 + 6 * x, 32 + 6 * z);
        }, (ax, ay, bx, by, cx, cy, dx, dy, color) -> counts[1]++);
        var paint = ZoneDraft.trace(2, 2, 7, 7, STOCKPILE, false, true, (x, z) -> z < 6, List.of());
        paint.draw(mesh);
        int first = counts[1];
        assertTrue(first > 36);
        assertEquals(49, counts[0]);
        mesh.finish();
        assertEquals(first, counts[1]);
        paint.draw(mesh);
        assertEquals(2 * first, counts[1]);
        assertEquals(49, counts[0]);
    }
}

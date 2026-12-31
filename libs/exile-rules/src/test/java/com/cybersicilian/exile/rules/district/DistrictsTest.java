package com.cybersicilian.exile.rules.district;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class DistrictsTest {
    @Test
    void sharedBoxKeepsTheSameOriginAndBoundAtCoordinateLimits() {
        int hi = Integer.MAX_VALUE, lo = Integer.MIN_VALUE;
        int[] calls = {0};
        Districts.box(hi, hi, lo, hi - 1, (x, z) -> {
            assertTrue(x < lo + Districts.MAX_SIDE);
            assertTrue(z >= hi - 1);
            assertTrue(++calls[0] <= Districts.MAX_SIDE * 2);
        });
        assertEquals(Districts.MAX_SIDE * 2, calls[0]);
    }

    private static final Districts.Ground ANYWHERE = (x, z) -> true;

    @Test
    void cellsPackAndUnpackAcrossChunks() {
        Cells c = new Cells();
        assertTrue(c.add(0, 0));
        assertFalse(c.add(0, 0), "a cell is added once");
        c.add(-1, -1);
        c.add(17, 300);
        c.add(-40, 15);
        assertEquals(4, c.size());
        Cells back = Cells.unpack(c.pack());
        assertEquals(4, back.size());
        assertTrue(back.contains(-1, -1) && back.contains(17, 300) && back.contains(-40, 15) && back.contains(0, 0));
        assertFalse(back.contains(1, 0));
        assertTrue(back.remove(17, 300));
        assertFalse(back.contains(17, 300));
        assertEquals(3, back.size());
    }

    @Test
    void aBoxPaintsANamedDistrictAndPaintingOverItGrowsIt() {
        Districts book = new Districts();
        Districts.District lot = book.paint(DistrictKind.WOODLOT, 40, -2, 44, 2, ANYWHERE, 0, 0).orElseThrow();
        assertEquals(25, lot.cells.size());
        assertEquals("East Woodlot", lot.name());
        Districts.District grown = book.paint(DistrictKind.WOODLOT, 44, -2, 48, 2, ANYWHERE, 0, 0).orElseThrow();
        assertEquals(lot.id, grown.id, "painting over a district of the same kind grows it");
        assertEquals(45, grown.cells.size());
        assertEquals(1, book.all().size());
    }

    @Test
    void oneDistrictPerCell() {
        Districts book = new Districts();
        Districts.District field = book.paint(DistrictKind.FIELD, 0, 0, 3, 3, ANYWHERE, 0, 0).orElseThrow();
        Districts.District pit = book.paint(DistrictKind.MINE, 2, 2, 5, 5, ANYWHERE, 0, 0).orElseThrow();
        assertEquals(16, field.cells.size(), "the field keeps its cells");
        assertEquals(12, pit.cells.size(), "the pit takes only the free ones");
        assertEquals(field.id, book.owner(2, 2).orElseThrow().id);
        assertTrue(book.paint(DistrictKind.MINE, 0, 0, 1, 1, ANYWHERE, 0, 0).isEmpty(), "nothing free: nothing painted");
    }

    @Test
    void aBoxTouchingTwoOfAKindJoinsThem() {
        Districts book = new Districts();
        book.paint(DistrictKind.PASTURE, 0, 0, 2, 2, ANYWHERE, 0, 0);
        book.paint(DistrictKind.FIELD, 3, 0, 3, 2, ANYWHERE, 0, 0);
        book.paint(DistrictKind.PASTURE, 6, 0, 8, 2, ANYWHERE, 0, 0);
        assertEquals(3, book.all().size());
        book.paint(DistrictKind.PASTURE, 2, 0, 6, 0, ANYWHERE, 0, 0);
        assertEquals(2, book.all().size(), "the two pastures are one");
        assertEquals(DistrictKind.FIELD, book.owner(3, 0).orElseThrow().kind, "the field between is untouched");
    }

    @Test
    void roadsCrossOtherDistricts() {
        Districts book = new Districts();
        Districts.District homes = book.paint(DistrictKind.RESIDENTIAL, 0, 0, 9, 9, ANYWHERE, 0, 0).orElseThrow();
        Districts.District road = book.road(List.of(new int[] {-5, 5}, new int[] {15, 5}), Districts.NARROW, ANYWHERE, 0, 0).orElseThrow();
        assertEquals(3, road.width());
        assertEquals(23 * 3, road.cells.size(), "21 columns, widened a block every way at the ends too");
        assertEquals(100, homes.cells.size(), "the road lies over the homes, which keep their cells");
        assertEquals(2, book.at(5, 5).size());
        assertEquals(homes.id, book.owner(5, 5).orElseThrow().id, "a road never owns a cell");
    }

    @Test
    void eraseStrikesCellsAndDropsEmptyDistricts() {
        Districts book = new Districts();
        book.paint(DistrictKind.STOCKPILE, 0, 0, 1, 1, ANYWHERE, 0, 0);
        Districts.District lot = book.paint(DistrictKind.WOODLOT, 5, 0, 9, 0, ANYWHERE, 0, 0).orElseThrow();
        assertEquals(6, book.erase(0, 0, 6, 1, ANYWHERE));
        assertEquals(1, book.all().size(), "the yard is gone");
        assertEquals(3, lot.cells.size());
    }

    @Test
    void groundTheCallerRefusesIsNeverPainted() {
        Districts book = new Districts();
        Districts.Ground land = (x, z) -> x < 3;
        Districts.District d = book.paint(DistrictKind.FIELD, 0, 0, 5, 0, land, 0, 0).orElseThrow();
        assertEquals(3, d.cells.size());
        assertTrue(book.paint(DistrictKind.FIELD, 10, 0, 12, 0, land, 0, 0).isEmpty(), "all off the land: refused");
    }

    @Test
    void namesFollowDirectionAndCount() {
        assertEquals("Central", Districts.direction(3, -4));
        assertEquals("North", Districts.direction(0, -40));
        assertEquals("Southwest", Districts.direction(-30, 30));
        Districts book = new Districts();
        book.paint(DistrictKind.MINE, 0, -40, 0, -40, ANYWHERE, 0, 0);
        assertEquals("North Pit II", book.paint(DistrictKind.MINE, 2, -40, 2, -40, ANYWHERE, 0, 0).orElseThrow().name());
        Districts.District d = book.all().get(0);
        assertTrue(book.rename(d.id, " Old Quarry "));
        assertEquals("Old Quarry", d.name());
        assertFalse(book.rename(d.id, "  "));
    }

    @Test
    void aPegSetsTheKindsSettingAndSurvivesARestore() {
        Districts book = new Districts();
        Districts.District d = book.paint(DistrictKind.MINE, 0, 0, 3, 3, ANYWHERE, 0, 0).orElseThrow();
        assertEquals("", d.peg());
        assertTrue(book.peg(d.id, " 12 "));
        assertEquals("12", d.peg());
        assertFalse(book.peg(d.id + 99, "8"));
        assertFalse(book.peg(d.id, "x".repeat(65)));
        Districts again = new Districts();
        Districts.District back = again.restore(d.id, d.kind, d.name(), d.cells, d.width());
        again.peg(back.id, d.peg());
        assertEquals("12", back.peg());
    }
}

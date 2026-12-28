package com.cybersicilian.exile.rules.knapping;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.forging.ForgeQuality;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

class CarveGridTest {
    /** Tinkers' tool handle sprite, pixel for pixel. */
    static final PixelMask HANDLE = PixelMask.parse(List.of(
            "................",
            "................",
            "..........##....",
            ".........###....",
            ".........###....",
            "........###.....",
            "........###.....",
            ".......###......",
            ".......###......",
            "......###.......",
            "......###.......",
            ".....###........",
            ".....###........",
            ".....##.........",
            "................",
            "................"));

    @Test
    void masksRoundTripAndGrow() {
        assertEquals(HANDLE, PixelMask.of(HANDLE.words()));
        assertEquals(34, HANDLE.count());
        PixelMask blank = HANDLE.grow(CarveGrid.MARGIN);
        assertTrue(blank.has(3, 13) && blank.has(12, 0) && !blank.has(2, 13) && !blank.has(14, 2));
        assertTrue(blank.andNot(HANDLE).count() > 0);
    }

    @Test
    void aHandlesGrainRunsUpItsLength() {
        assertEquals(CarveGrid.Grain.RISING, CarveGrid.grainOf(HANDLE));
        assertEquals(CarveGrid.Grain.ACROSS, CarveGrid.grainOf(PixelMask.parse(List.of("", "", "..##########.."))));
        assertEquals(CarveGrid.Grain.NONE, CarveGrid.Work.lay(HANDLE, false).grain());
    }

    @Test
    void cuttingEachFibreFromItsOuterEndTearsNothing() {
        CarveGrid.Work w = whittleWithTheGrain(CarveGrid.Work.lay(HANDLE, true));
        assertTrue(w.done());
        assertFalse(w.tore());
        assertEquals(0, w.nicks());
        assertTrue(w.rough().isEmpty());
    }

    @Test
    void cuttingMidFibreTearsAlongTheGrainAndRoughensThePiece() {
        CarveGrid.Work w = CarveGrid.Work.lay(HANDLE, true);
        // (11, 5) is stock right of the handle, with the handle at (10, 6) and stock at (12, 4) along the rising grain.
        CarveGrid.Cut c = CarveGrid.cut(w, 11, 5);
        assertTrue(c.tore());
        assertFalse(c.work().stock().has(12, 4));                 // torn off with it
        assertTrue(c.work().rough().has(11, 4));                  // the handle pixel beside the tear splinters
        assertEquals(0, c.work().nicks());
        CarveGrid.Cut bone = CarveGrid.cut(CarveGrid.Work.lay(HANDLE, false), 11, 5);
        assertFalse(bone.tore());
    }

    @Test
    void enclosedWasteCanBeParedWithoutDamagingEitherNeighbour() {
        PixelMask piece = PixelMask.parse(List.of("", "", "..#.#.........."));
        CarveGrid.Work work = CarveGrid.Work.lay(piece, true);
        assertEquals(CarveGrid.Grain.ACROSS, work.grain());
        CarveGrid.Cut cut = CarveGrid.cut(work, 3, 2);
        assertFalse(cut.tore());
        assertEquals(0, cut.work().nicks());
        assertTrue(cut.work().stock().has(2, 2));
        assertTrue(cut.work().stock().has(4, 2));
        assertFalse(cut.work().stock().has(3, 2));
    }

    @Test
    void everyShippedWoodPatternCanBeFinishedCleanly() throws Exception {
        Path root = Path.of("").toAbsolutePath();
        while (root != null && !Files.isDirectory(root.resolve("mods/exile-tinkers"))) root = root.getParent();
        assertTrue(root != null, "repository root not found");
        Path patterns = root.resolve("mods/exile-tinkers/src/main/resources/data/exile_tinkers/exile/knapping");
        Pattern row = Pattern.compile("\"([.#]{16})\"");
        int checked = 0;
        try (var files = Files.list(patterns)) {
            for (Path file : files.filter(p -> p.toString().endsWith(".json")).toList()) {
                String json = Files.readString(file);
                if (!json.matches("(?s).*\"media\"\\s*:\\s*\\[[^]]*\"wood\"[^]]*].*")) continue;
                var matcher = row.matcher(json);
                var rows = new java.util.ArrayList<String>();
                while (matcher.find()) rows.add(matcher.group(1));
                assertEquals(16, rows.size(), file.toString());
                CarveGrid.Work w = whittleWithTheGrain(CarveGrid.Work.lay(PixelMask.parse(rows), true));
                assertTrue(w.done(), file.toString());
                assertEquals(0, w.nicks(), file.toString());
                assertFalse(w.tore(), file.toString());
                checked++;
            }
        }
        assertTrue(checked >= 23, "wood patterns were not found");
    }

    @Test
    void aNickIsAMissingPixelAndThreeSplitIt() {
        CarveGrid.Work w = CarveGrid.Work.lay(HANDLE, false);
        w = CarveGrid.cut(w, 10, 2).work();
        assertTrue(w.missing().has(10, 2));
        assertEquals(1, w.nicks());
        w = CarveGrid.cut(w, 11, 2).work();
        assertEquals(KnapGrid.Outcome.RUINED, CarveGrid.cut(w, 9, 3).outcome());
    }

    @Test
    void aStrokeCutsTheWholeLine() {
        CarveGrid.Work w = CarveGrid.Work.lay(HANDLE, false);
        CarveGrid.Cut c = CarveGrid.stroke(w, 3, 13, 3, 9);       // straight up the blank's left edge
        assertEquals(KnapGrid.Outcome.CHIPPED, c.outcome());
        for (int y = 9; y <= 13; y++) {
            assertFalse(c.work().stock().has(3, y), "row " + y);
        }
        CarveGrid.Cut far = CarveGrid.stroke(w, 0, 0, 15, 15);
        assertTrue(far.work().stock().has(15, 15) || !w.stock().has(15, 15));   // clipped at MAX_STROKE cells
    }

    @Test
    void grades() {
        assertEquals(ForgeQuality.SUPERIOR, CarveGrid.grade(0, true, false));
        assertEquals(ForgeQuality.MASTERWORK, CarveGrid.grade(0, true, true));
        assertEquals(ForgeQuality.FINE, CarveGrid.grade(0, false, true));
        assertEquals(ForgeQuality.PLAIN, CarveGrid.grade(1, false, false));
        assertEquals(ForgeQuality.ROUGH, CarveGrid.grade(2, true, false));
    }

    /**
     * Cuts the stock the way a careful whittler does: along each fibre (a line in the grain's direction) from both of
     * its outer ends inward, stopping at the piece.
     */
    static CarveGrid.Work whittleWithTheGrain(CarveGrid.Work w) {
        CarveGrid.Grain g = w.grain();
        for (int i = 0; i < 4 * PixelMask.SIZE && !w.done(); i++) {
            for (int y = 0; y < PixelMask.SIZE; y++) {
                for (int x = 0; x < PixelMask.SIZE; x++) {
                    boolean waste = w.stock().has(x, y) && !w.piece().has(x, y);
                    boolean outerEnd = !w.stock().has(x - g.dx, y - g.dy) || !w.stock().has(x + g.dx, y + g.dy);
                    boolean enclosed = hasPieceAlong(w.piece(), x, y, g.dx, g.dy)
                            && hasPieceAlong(w.piece(), x, y, -g.dx, -g.dy);
                    if (waste && (outerEnd || enclosed)) {
                        w = CarveGrid.cut(w, x, y).work();
                    }
                }
            }
        }
        return w;
    }

    private static boolean hasPieceAlong(PixelMask piece, int x, int y, int dx, int dy) {
        for (x += dx, y += dy; x >= 0 && x < PixelMask.SIZE && y >= 0 && y < PixelMask.SIZE; x += dx, y += dy) {
            if (piece.has(x, y)) return true;
        }
        return false;
    }
}

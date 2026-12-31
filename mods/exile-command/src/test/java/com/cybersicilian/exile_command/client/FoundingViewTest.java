package com.cybersicilian.exile_command.client;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile.rules.work.job.WorkPlan.Work;
import java.util.EnumSet;
import java.util.List;
import org.junit.jupiter.api.Test;

class FoundingViewTest {
    @Test void distinguishLandUsesAndMatchEachWorkerToTheirGround() {
        var seen = EnumSet.noneOf(FieldGlyph.class);
        for (var k : DistrictKind.values()) {
            assertTrue(seen.add(FieldGlyph.of(k)), k.name());
            assertFalse(k.trade.isEmpty());
        }
        assertSame(FieldGlyph.of(DistrictKind.MINE), FieldGlyph.of(Work.DIG));
        assertSame(FieldGlyph.of(DistrictKind.WOODLOT), FieldGlyph.of(Work.FELL));
        assertSame(FieldGlyph.of(DistrictKind.FIELD), FieldGlyph.of(Work.FARM));
        assertSame(FieldGlyph.of(DistrictKind.WORKSHOP), FieldGlyph.of(Work.MAKE));
        seen.clear();
        for (var work : Work.values()) assertTrue(seen.add(FieldGlyph.of(work)));
    }

    @Test void campStatusLeavesRoomForConfirmAtEveryWidth() {
        for (int w = 298; w <= 458; w++) {
            var g = new CampTable(w);
            assertTrue(g.status() - 22 >= 84);
            assertTrue(g.action() - g.status() - 11 >= 119);
            assertTrue(w - g.action() - 6 >= 56);
        }
    }

    @Test void aNewSettlerCannotTurnAnOldLocationClickIntoAHire() {
        var targets = new TableIntent<CampRows, CampRows>(r -> r);
        var first = CampRows.choose(true, false, true, false);
        var latest = CampRows.choose(false, true, true, true);
        assertEquals(CampRows.YARD, first.get(1));
        assertEquals(CampRows.INVITATION, latest.get(1));
        targets.paint(first, 0, 4, 1, 60, 86);
        assertFalse(targets.accept(1, latest.get(1)));
        targets.paint(latest, 0, 4, 1, 60, 86);
        assertFalse(targets.accept(1, latest.get(1)));
        assertTrue(targets.accept(1, latest.get(1)));
        targets.paint(List.of(), 0, 4, 1, 60, 86);
        assertFalse(targets.accept(1, latest.get(1)));
    }

    @Test void learningPipsCanNeverRunIntoTheNextCell() {
        assertEquals(0, SkillTable.learningTicks(Integer.MIN_VALUE));
        assertEquals(0, SkillTable.learningTicks(1));
        assertEquals(1, SkillTable.learningTicks(2));
        assertEquals(2, SkillTable.learningTicks(3));
        assertEquals(2, SkillTable.learningTicks(Integer.MAX_VALUE));
    }

    @Test void narrowNavigationStillFitsEveryFullTitleAndHitsEveryPixel() {
        int[] caption = {24, 29, 30, 41, 24, 30, 30, 42};
        for (int w = 298; w <= 458; w++) {
            var g = new TownGrid(w);
            for (int i = 0; i < caption.length; i++) {
                int start = g.tab(i, 8), stop = g.tab(i + 1, 8);
                assertTrue(stop - start >= caption[i] + 4);
                for (int x = start; x < stop; x++) assertEquals(i, g.tabAt(x, 8));
            }
            assertEquals(0, g.tab(0, 8));
            assertEquals(w, g.tab(8, 8));
            assertEquals(-1, g.tabAt(w, 8));
        }
    }
}

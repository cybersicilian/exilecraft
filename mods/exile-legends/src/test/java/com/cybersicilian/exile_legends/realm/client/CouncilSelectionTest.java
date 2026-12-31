package com.cybersicilian.exile_legends.realm.client;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile_legends.realm.CouncilNetwork.Line;
import java.util.List;
import org.junit.jupiter.api.Test;

class CouncilSelectionTest {
    private final Line route = new Line("River Road", "Trail", "Quote", "");
    private final Line offer = new Line("River Road", "16 → 2", "Protect one shift", "Release Surplus");
    private final Line peace = new Line("Neighbours", "Peace", "Next season", "Hold Peace");

    @Test void nextDecisionSkipsReportsAndNeverSigns() {
        var lines = List.of(route, offer, route, peace);
        assertEquals(1, CouncilSelection.decision(lines, 0, 1));
        assertEquals(3, CouncilSelection.decision(lines, 0, -1));
        assertEquals(1, CouncilSelection.decision(lines, 3, 1));
        assertEquals(-1, CouncilSelection.decision(List.of(route), 0, 1));
    }

    @Test void refreshRetainsOnlyAnUnambiguousRow() {
        var changed = new Line("River Road", "12 → 3", "Cover changed", "Release Surplus");
        assertEquals(2, CouncilSelection.restore(List.of(route, peace, changed), offer, 1));
        assertEquals(1, CouncilSelection.restore(List.of(offer, peace, changed), offer, 1));
        assertEquals(1, CouncilSelection.restore(List.of(route, peace), offer, 1));
    }

    @Test void everyConditionIsNecessaryToSign() {
        for (int f = 0; f < 16; f++) for (int pages = 1; pages < 9; pages++) for (int p = 0; p <= pages; p++) {
            assertEquals(f == 9 && p + 1 == pages, CouncilSelection.canSign((f & 1) != 0, (f & 2) != 0,
                    (f & 4) != 0, (f & 8) != 0, p, pages));
        }
    }

    @Test void tabTargetsAndColumnsFitEverySupportedWidth() {
        for (int w = 320; w < 801; w++) {
            var layout = CouncilLayout.fit(w, 300);
            assertEquals(layout.left(), layout.tab(0, 5));
            assertEquals(layout.right(), layout.tab(5, 5));
            for (int i = 0; i < 5; i++) assertTrue(layout.tab(i + 1, 5) - layout.tab(i, 5) >= 59);
            assertTrue(layout.split() - layout.left() - layout.figureWidth() - layout.markerWidth() >= 74);
            assertTrue(layout.sameLine(74,layout.figureWidth()));
            assertTrue(layout.sameLine(layout.captionWidth(),0));
            assertFalse(layout.sameLine(74,layout.figureWidth()+1));
            assertFalse(layout.sameLine(layout.captionWidth(),5));
        }
    }
}

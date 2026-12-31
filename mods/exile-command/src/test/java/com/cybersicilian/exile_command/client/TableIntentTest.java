package com.cybersicilian.exile_command.client;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class TableIntentTest {
    record Person(int id, String activity) {}

    @Test void aLateUpdateNeverTransfersAnOrderToAnotherResident() {
        var a = new Person(8, "Felling");
        var b = new Person(4, "Mining");
        var guard = new TableIntent<Person, Integer>(Person::id);
        assertFalse(guard.accept(0, a));
        guard.paint(List.of(a, b), 0, 2, 0, 12, 16);
        assertTrue(guard.accept(0, new Person(8, "Hauling")));
        assertFalse(guard.accept(0, b));
        guard.paint(List.of(b), 0, 2, 0, 12, 16);
        guard.paint(List.of(b), 0, 2, 0, 12, 16);
        assertFalse(guard.accept(0, b));
        assertTrue(guard.accept(0, b));
        assertFalse(guard.accept(1, a));
        guard.reset();
        assertFalse(guard.accept(0, b));
    }

    @Test void deliberateMotionOrScrollAllowsDirectSelection() {
        var guard = new TableIntent<String, String>(s -> s);
        guard.paint(List.of("A", "B"), 0, 1, 0, 9, 9);
        guard.paint(List.of("B", "C"), 0, 1, 0, 10, 9);
        assertTrue(guard.accept(0, "B"));
        guard.paint(List.of("B", "C"), 1, 1, 1, 10, 9);
        assertTrue(guard.accept(1, "C"));
        assertFalse(guard.accept(0, "B"));
    }

    @Test void keyboardAndPointerRequireExistingVisibleTargets() {
        for (int count = 0; count < 49; count++) for (int top = 0; top <= count; top++) {
            for (int i = -1; i <= count; i++) {
                boolean target = i >= top && i < Math.min(top + 5, count);
                assertEquals(target, TableIntent.selected(i, top, 5, count));
            }
            assertEquals(-1, TableIntent.at(top, 5, 18, -1));
            assertEquals(top + 4, TableIntent.at(top, 5, 18, 89));
            assertEquals(-1, TableIntent.at(top, 5, 18, 90));
        }
    }

    @Test void allSixSkillsAndPostingTargetsUseTheAvailablePanel() {
        for (int w = 298; w <= 458; w++) {
            var g = new SkillGrid(w);
            assertTrue(g.action() - g.rate() >= 28);
            assertTrue(w - g.action() >= 40);
            for (int i = 0; i < 6; i++) {
                assertEquals(i, g.slot(g.start(i)));
                assertEquals(i, g.slot(g.start(i + 1) - 1));
            }
            assertEquals(-1, g.slot(g.left() - 1));
            assertEquals(-1, g.slot(g.rate()));
            assertEquals(-1, g.turn(g.rate()));
            assertEquals(1, g.turn(g.action() - 1));
            assertEquals(-1, g.page(g.action()));
            assertEquals(1, g.page(w - 1));
        }
    }
}

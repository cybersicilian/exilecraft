package com.cybersicilian.exile_command.client;

import static org.junit.jupiter.api.Assertions.*;
import static org.lwjgl.glfw.GLFW.*;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

final class WorkFiltersTest {
    @Test void freeHandAndSearchControlsFitWithAndWithoutAHistory() {
        for (int width = 298; width <= 458; width++) for (var back : List.of(false, true)) {
            var area = new RosterBar.Layout(width, back);
            assertEquals(back ? 18 : 0, area.start());
            assertTrue(area.clear() - area.start() >= 104);
            assertEquals(17, area.count() - area.clear());
            assertTrue(area.toggle() - area.count() >= 74);
            assertEquals(84, area.width() - area.toggle());
        }
    }

    @Test void orderAndWindowBoundariesAreNotOffByOne() {
        assertEquals("0", RosterBar.range(0, 0));
        assertEquals("48", RosterBar.range(0, 48));
        assertEquals("1–48/49", RosterBar.range(0, 49));
        assertEquals("49–96/96", RosterBar.range(1, 96));
        assertEquals("97–108/108", RosterBar.range(2, 108));
    }

    @Test void keepJobFilterOnReturnWithoutChangingTheGoodsEscapeKey() {
        var filter = new TableSearch<String>(s -> s, () -> {}).retainOnBack();
        filter.start();
        for (char c : "Book_bi".toCharArray()) assertTrue(filter.typed(c));
        assertEquals("Book bi", filter.value());
        assertTrue(filter.key(GLFW_KEY_ENTER, false));
        assertFalse(filter.key(GLFW_KEY_ESCAPE, false));
        assertEquals(List.of("Bookbinder"), filter.rows(List.of("Bookbinder", "Cartographer")));
        filter.replace("smithing");
        var jobs = List.of("Armorer Smithing", "Fletcher Archery", "Smith Smithing", "Toolsmith Smithing", "Weaponsmith Smithing");
        assertEquals(4, filter.rows(jobs).size());
        filter.replace("smithing arm");
        assertEquals(List.of("Armorer Smithing"), filter.rows(jobs));
        filter.start();
        assertTrue(filter.key(GLFW_KEY_ESCAPE, false));
        assertEquals(jobs, filter.rows(jobs));
        var goods = new TableSearch<String>(s -> s, () -> {});
        goods.replace("ingot");
        assertTrue(goods.key(GLFW_KEY_ESCAPE, false));
        assertFalse(goods.filtered());
    }

    @Test void catalogReloadDropsCachedMatchesWithoutDiscardingTheFilter() {
        var key = new String[]{"Reading"};
        var filter = new TableSearch<String>(s -> key[0], () -> {});
        var jobs = List.of("Bookbinder");
        filter.replace("read");
        assertSame(jobs.getFirst(), filter.rows(jobs).getFirst());
        key[0] = "Bookmaking";
        filter.invalidate();
        assertTrue(filter.rows(jobs).isEmpty());
        assertEquals("read", filter.value());
    }

    @Test void keyboardMouseAndServerUseOneBoundedNameAndSelection() {
        var bar = new RosterBar(() -> {});
        var a = new RosterBar.Layout(298, true);
        var worker = new UUID(0, 98);
        bar.click(10, a);
        assertFalse(bar.find.typing());
        bar.click(a.start(), a);
        for (int i = 0; i < 100; i++) bar.find.typed('a');
        assertEquals(48, bar.request(null).name().length());
        assertTrue(bar.request(null).reveal().isEmpty());
        assertEquals(worker, bar.request(worker).reveal().orElseThrow());
        bar.click(a.clear(), a);
        assertFalse(bar.filtered());
        assertFalse(bar.find.typing());
        bar.find.replace("b".repeat(90));
        assertEquals(48, bar.request(worker).name().length());
    }
}

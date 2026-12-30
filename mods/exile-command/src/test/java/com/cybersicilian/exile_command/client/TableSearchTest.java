package com.cybersicilian.exile_command.client;

import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.lwjgl.glfw.GLFW.*;

class TableSearchTest {
    private int changes;
    private final TableSearch<String> find = new TableSearch<>(s -> s, () -> changes++);
    private final List<String> goods = IntStream.range(0, 256).mapToObj(i -> "item_" + i).toList();

    @Test void typeThroughToTheLastLineWithoutIssuingCommands() {
        assertSame(goods, find.rows(goods));
        assertTrue(find.key(GLFW_KEY_SLASH, false));
        assertTrue(find.typed('/'));
        assertTrue(find.key(GLFW_KEY_M, false), "typing must never open another panel");
        for (char c : "255 ItEm".toCharArray()) assertTrue(find.typed(c));
        assertEquals(List.of("item_255"), find.rows(goods));
        assertSame(find.rows(goods), find.rows(goods));
        assertTrue(find.key(GLFW_KEY_ENTER, false), "the first return only finishes typing");
        assertFalse(find.key(GLFW_KEY_ENTER, false));
        assertEquals(8, changes);
        assertTrue(find.key(GLFW_KEY_ESCAPE, false));
        assertSame(goods, find.rows(goods));
        assertFalse(find.key(GLFW_KEY_ESCAPE, false));
    }

    @Test void filterSurvivesFreshStockButNeverUsesAnOldRow() {
        assertTrue(find.key(GLFW_KEY_F, true));
        for (char c : "iron_sh".toCharArray()) find.typed(c);
        assertEquals(List.of("iron_sheet"), find.rows(List.of("iron_sheet", "iron_ingot")));
        assertTrue(find.rows(List.of("copper_sheet")).isEmpty());
        assertTrue(find.key(GLFW_KEY_BACKSPACE, false));
        assertEquals(List.of("iron_screw"), find.rows(List.of("iron_screw", "iron_ingot")));
        assertFalse(find.key(GLFW_KEY_PAGE_DOWN, false));
        assertFalse(find.typed('x'));
        find.clear();
        assertFalse(find.filtered());
    }
}

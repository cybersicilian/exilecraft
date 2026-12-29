package com.cybersicilian.exile_core.ledger.client;

import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.lwjgl.glfw.GLFW;

class GuideCursorTest {
    @Test void followsKeyboardWheelAndFiltersWithoutStealingPageKeys() {
        var cursor = new GuidesPage.Cursor<String>();
        var list = List.of("A","B","C");
        var scroll = new ListScroll();
        cursor.visible(list, 0, 2);
        assertEquals("A", cursor.selection());
        assertTrue(cursor.move(GLFW.GLFW_KEY_DOWN, list, scroll));
        assertEquals("B", cursor.selection());
        cursor.move(GLFW.GLFW_KEY_DOWN, list, scroll);
        int from = scroll.from(3,2,0,0,80,40);
        assertEquals(1, from);
        cursor.visible(list, from, 2);
        assertEquals("C", cursor.selection());
        assertFalse(cursor.move(GLFW.GLFW_KEY_RIGHT, list, scroll));
        assertFalse(cursor.move(GLFW.GLFW_KEY_PAGE_DOWN, list, scroll));
        cursor.visible(list, 0, 2);
        assertEquals("A", cursor.selection());
        cursor.visible(List.of("B"), 0, 2);
        assertEquals("B", cursor.selection());
        cursor.visible(List.of(), 0, 2);
        assertNull(cursor.selection());
    }
}

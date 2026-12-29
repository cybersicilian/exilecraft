package com.cybersicilian.exile_core.hints;

import static org.junit.jupiter.api.Assertions.*;
import com.cybersicilian.exile.rules.hints.Hint;
import com.cybersicilian.exile.rules.hints.HintBook;
import java.util.List;
import org.junit.jupiter.api.Test;

class HintHistoryTest {
    private static HintBook book(String line) {
        return new HintBook(List.of(new Hint("a","look",null,line,0,0,null,false),
                new Hint("b","look",null,"two",0,0,null,false)));
    }

    @Test void invalidatesOnHistoryClearReloadAndRestore() {
        var seen = new HintsSeen();
        var book = book("one");
        for (int i=0; i<1000; i++) seen.add("unrelated" + i);
        seen.add("a", 2);
        var before = seen.visible(book);
        assertEquals(List.of("one"), before);
        assertSame(before, seen.visible(book));
        var saved = seen.serializeNBT(null);
        seen.add("b");
        assertEquals(List.of("two","one"), seen.visible(book));
        seen.clearLines(List.of("one"), seen.visible(book));
        assertEquals(List.of("two"), seen.visible(book));
        seen.showLine("one");
        assertEquals(List.of("two","one"), seen.visible(book));
        seen.deserializeNBT(null, saved);
        assertEquals(before, seen.visible(book));
        assertEquals(List.of("new"), seen.visible(book("new")));
        seen.clear();
        assertTrue(seen.visible(book).isEmpty());
    }
}

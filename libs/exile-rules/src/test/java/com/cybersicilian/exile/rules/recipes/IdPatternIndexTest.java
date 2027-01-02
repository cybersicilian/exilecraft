package com.cybersicilian.exile.rules.recipes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class IdPatternIndexTest {
    private record Rule(String name, IdPatterns patterns) {
        Rule(String name, String... patterns) { this(name, new IdPatterns(List.of(patterns))); }
    }

    @Test
    void orderedSnapshotKeepsTheFirstMatchAcrossPatternKinds() {
        var wood = new Rule("wood", "*:oak_*", "exile:cut/*");
        var exact = new Rule("exact", "exile:oak_stump", " exile:cut/log ", "other:unit");
        var mix = new Rule("mix", "exile:*", "ot*er:*", "other:unit");
        var all = new Rule("all", "*");
        var rows = new ArrayList<>(List.of(wood, exact, mix, all));
        var index = new IdPatterns.Index<>(rows, Rule::patterns);
        rows.clear();
        assertEquals(List.of(wood, exact, mix, all), index.rows());
        assertThrows(UnsupportedOperationException.class, () -> index.rows().clear());
        assertSame(wood, index.match("exile", "oak_stump"));
        assertSame(wood, index.match("exile", "cut/log"));
        assertSame(exact, index.match("other", "unit"));
        assertSame(mix, index.match("exile", "log"));
        assertSame(mix, index.match("other", "log"));
        assertSame(all, index.match("third", "log"));
    }

    @Test
    void exactIdsStayQualifiedAndMissingRowsStayMissing() {
        var rules = List.of(new Rule("bare", "chair"), new Rule("first", "a:chair"),
                new Rule("second", "a:chair", "b:chair"), new Rule("folder", "c:chair/*"));
        var index = new IdPatterns.Index<>(rules, Rule::patterns);
        assertEquals(1, index.first("a", "chair"));
        assertEquals(2, index.first("b", "chair"));
        assertEquals(3, index.first("c", "chair/oak/red"));
        assertEquals(-1, index.first("c", "chair"));
        assertNull(index.match("minecraft", "chair"));
        assertNull(new IdPatterns.Index<Rule>(List.of(), Rule::patterns).match("a", "chair"));
    }
}

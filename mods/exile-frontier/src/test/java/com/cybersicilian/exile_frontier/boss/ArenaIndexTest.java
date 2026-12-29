package com.cybersicilian.exile_frontier.boss;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class ArenaIndexTest {
    static class Boss { int x; }
    static class OtherBoss extends Boss {}

    @Test void presenceUsesCurrentPositionAndRequestedType() {
        var index = new ArenaIndex.Residents<Boss>();
        assertFalse(index.any(Boss.class, b -> true));
        var boss = new Boss();
        index.add(boss);
        assertFalse(index.any(OtherBoss.class, b -> true));
        assertTrue(index.any(Boss.class, b -> b.x == 0));
        boss.x = 100;
        assertFalse(index.any(Boss.class, b -> b.x == 0));
        assertTrue(index.any(Boss.class, b -> b.x == 100));
    }

    @Test void rejoiningIsIdempotentAndSubclassesAreIncluded() {
        var index = new ArenaIndex.Residents<Boss>();
        var first = new OtherBoss();
        var second = new Boss();
        index.add(first);
        index.add(first);
        index.add(second);
        var seen = new java.util.ArrayList<Boss>();
        assertFalse(index.any(Boss.class, b -> { seen.add(b); return false; }));
        assertEquals(2, seen.size());
        assertTrue(seen.contains(first) && seen.contains(second));
    }
}

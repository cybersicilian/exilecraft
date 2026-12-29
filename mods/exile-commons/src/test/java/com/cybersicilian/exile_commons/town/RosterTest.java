package com.cybersicilian.exile_commons.town;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;

class RosterTest {
    @Test void mutationsEvenThroughViewsInvalidateButReadingDoesNot() {
        var people = new Roster<String>();
        var dirty = new AtomicBoolean();
        people.invalidate = () -> dirty.set(true);
        people.addAll(List.of("a", "b", "c"));
        assertTrue(dirty.getAndSet(false));
        assertEquals("b", people.get(1));
        assertFalse(dirty.get());
        people.set(0, "d");
        assertTrue(dirty.getAndSet(false));
        var it = people.iterator();
        it.next();
        it.remove();
        assertTrue(dirty.getAndSet(false));
        people.subList(0, 1).clear();
        assertTrue(dirty.getAndSet(false));
        people.removeIf("c"::equals);
        assertTrue(dirty.getAndSet(false));
        assertTrue(people.isEmpty());
    }
}

package com.cybersicilian.exile.rules.ask;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

class SpreadTest {
    private static final Function<String, Character> FIRST = s -> s.charAt(0);

    @Test
    void oneOfEachBeforeASecondOfAny() {
        assertEquals(List.of("b1", "s1", "w1", "b2"), Spread.of(List.of("b1", "b2", "b3", "s1", "w1"), FIRST, 2, 12));
    }

    @Test
    void stopsAtTheMost() {
        assertEquals(List.of("b1", "s1"), Spread.of(List.of("b1", "b2", "s1", "w1"), FIRST, 2, 2));
        assertEquals(List.of(), Spread.of(List.of(), FIRST, 2, 2));
    }
}

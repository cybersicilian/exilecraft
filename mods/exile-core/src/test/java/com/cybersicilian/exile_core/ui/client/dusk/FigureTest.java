package com.cybersicilian.exile_core.ui.client.dusk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;
import org.junit.jupiter.api.Test;

class FigureTest {
    @Test
    void theSameLineOnTwoCardsMatchesWhateverItsFigure() {
        assertEquals(Figure.of("Attack Damage: 7.5").line(), Figure.of("Attack Damage: 12").line());
        assertEquals(7.5, Figure.of("Attack Damage: 7.5").value());
        assertEquals(250, Figure.of("Durability: 120 / 250").value());
        assertEquals(1250, Figure.of("Durability: 1,250").value());
        assertEquals(-3, Figure.of("-3 Armor").value());
        assertNull(Figure.of("Keen"));
    }

    @Test
    void formatsShort() {
        assertEquals("2", Figure.format(2));
        assertEquals("1.5", Figure.format(1.5));
        assertEquals("0.25", Figure.format(0.25));
        assertEquals("10", Figure.format(10));
    }

    @Test
    void someFiguresAreBetterSmall() {
        Set<String> words = Set.of("weight");
        assertTrue(Figure.of("Weight: 4").smallerIsBetter(words));
        assertFalse(Figure.of("Armor: 4").smallerIsBetter(words));
    }
}

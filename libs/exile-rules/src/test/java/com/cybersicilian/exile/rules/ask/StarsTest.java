package com.cybersicilian.exile.rules.ask;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import org.junit.jupiter.api.Test;

/** Stars from effort (Ian, 2026-12-07): verb, travel, worth and rush, one to five, and the ladder they pick. */
class StarsTest {
    static int rate(Ask.Kind verb, double travel, long worth, int days) {
        return Stars.rate(new Stars.Effort(verb, travel, worth, days), Stars.Scale.DEFAULT);
    }

    @Test
    void smallJobsAreOneStar() {
        assertEquals(1, rate(Ask.Kind.DELIVERY, 0, 30, 3));
    }

    @Test
    void eachHardshipAddsAStar() {
        assertEquals(2, rate(Ask.Kind.ERRAND, 0, 30, 3), "a fetch");
        assertEquals(2, rate(Ask.Kind.DELIVERY, 300, 30, 3), "travel");
        assertEquals(2, rate(Ask.Kind.DELIVERY, 0, 100, 3), "worth");
        assertEquals(2, rate(Ask.Kind.DELIVERY, 0, 30, 2), "a rush");
        assertEquals(4, rate(Ask.Kind.UNDERTAKING, 0, 30, 3), "an undertaking weighs three");
    }

    @Test
    void heldBetweenOneAndFive() {
        assertEquals(5, rate(Ask.Kind.UNDERTAKING, 5000, 10_000, 1));
        assertEquals(1, Stars.rate(new Stars.Effort(Ask.Kind.DELIVERY, 0, 0, 9),
                new Stars.Scale(java.util.Map.of(Ask.Kind.DELIVERY, -3), List.of(), List.of(), 0)));
    }

    @Test
    void ladderHasAStepPerStar() {
        assertEquals(0, Stars.Table.DEFAULT.step(1).gift());
        assertEquals(2.0, Stars.Table.DEFAULT.step(9).pay(), "past five reads as five");
        assertThrows(IllegalArgumentException.class, () -> new Stars.Table(Stars.Scale.DEFAULT,
                List.of(new Stars.Step(1, 1, 1, 0, 0))));
    }

    @Test
    void glyphs() {
        assertEquals("★★★☆☆", Stars.glyphs(3));
        assertEquals("", Stars.glyphs(0));
        assertEquals("4\u2605", Stars.compact(4));
    }
}

package com.cybersicilian.exile.rules.work;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CadenceTest {
    private static final int TEMPO = 12;

    /** The swing after {@code strokes} more strokes, each {@code gap} ticks after the last. */
    private static Cadence strokes(Cadence from, int strokes, int gap) {
        Cadence c = from;
        long now = from == Cadence.NONE ? 1000 : from.last() + gap;
        for (int i = 0; i < strokes; i++, now += gap) c = c.stroke(now, TEMPO, Cadence.WINDOW);
        return c;
    }

    @Test
    void theFirstStrokeIsPlain() {
        Cadence first = strokes(Cadence.NONE, 1, TEMPO);
        assertEquals(0, first.run());
        assertEquals(1, first.worth(TEMPO));
    }

    @Test
    void strokesInTimeDeepenTheSwing() {
        assertEquals(0, strokes(Cadence.NONE, Cadence.FOUND, TEMPO).depth());
        assertEquals(1, strokes(Cadence.NONE, Cadence.FOUND + 1, TEMPO).depth());
        Cadence full = strokes(Cadence.NONE, Cadence.FULL + 1, TEMPO);
        assertEquals(2, full.depth());
        assertEquals(Cadence.FULL, strokes(full, 20, TEMPO).run(), "a swing is never deeper than full");
    }

    @Test
    void strokesOnOneTickAndAHeldButtonAreWorthOneEach() {
        assertEquals(1, strokes(Cadence.NONE, 50, 0).worth(TEMPO));
        assertEquals(1, strokes(Cadence.NONE, 50, Cadence.HELD_GAP).worth(TEMPO));
    }

    @Test
    void rushingHalvesItAndLateKeepsItAndAPauseEndsIt() {
        Cadence full = strokes(Cadence.NONE, Cadence.FULL + 1, TEMPO);
        assertEquals(Cadence.FULL / 2, strokes(full, 1, 2).run());
        assertEquals(Cadence.FULL, strokes(full, 1, 3 * TEMPO).run(), "time to load the next piece");
        assertEquals(0, strokes(full, 1, 5 * TEMPO).run());
    }

    @Test
    void aFullSwingBeatsAHeldButtonAtEveryTempo() {
        for (int tempo = 6; tempo <= 20; tempo++) {
            int worth = new Cadence(Cadence.FULL, 0).worth(tempo);
            double held = tempo / (double) Cadence.HELD_GAP;
            assertTrue(worth > held, "tempo " + tempo + ": " + worth + " against " + held);
            assertTrue(worth <= held + 2, "tempo " + tempo + " pays too much: " + worth);
        }
    }

    @Test
    void skillWidensTheWindowButNeverReachesAHeldButton() {
        assertEquals(3, Cadence.window(1));
        assertEquals(4, Cadence.window(30));
        assertEquals(5, Cadence.window(99));
        assertTrue(new Cadence(0, 0).inTime(TEMPO + 5, TEMPO, 5));
        assertTrue(!new Cadence(0, 0).inTime(Cadence.HELD_GAP, TEMPO, Cadence.window(99)));
    }
}

package com.cybersicilian.exile.rules.work;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.work.Cadence.Hit;
import org.junit.jupiter.api.Test;

class CadenceTest {
    private static final int TEMPO = 12;

    /** The swing after {@code strokes} more strokes of an even beat, each {@code gap} ticks after the last. */
    private static Cadence strokes(Cadence from, int strokes, int gap) {
        Cadence c = from;
        long now = from == Cadence.NONE ? 1000 : from.last() + gap;
        for (int i = 0; i < strokes; i++, now += gap) c = c.stroke(now, TEMPO, Cadence.WINDOW, Phrase.EVEN);
        return c;
    }

    @Test
    void theFirstStrokeIsPlain() {
        Cadence first = strokes(Cadence.NONE, 1, TEMPO);
        assertEquals(0, first.run());
        assertEquals(1, first.worth(TEMPO));
    }

    @Test
    void strokesInTimeDeepenTheSwingAndTrueOnesTwiceAsFast() {
        int good = TEMPO + 2;
        assertEquals(0, strokes(Cadence.NONE, Cadence.FOUND, good).depth());
        assertEquals(1, strokes(Cadence.NONE, Cadence.FOUND + 1, good).depth());
        assertEquals(1, strokes(Cadence.NONE, Cadence.FOUND, TEMPO).depth());
        Cadence full = strokes(Cadence.NONE, Cadence.FULL + 1, good);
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
        for (int tempo = 8; tempo <= 20; tempo++) {
            int worth = new Cadence(Cadence.FULL, 0).worth(tempo);
            double held = tempo / (double) Cadence.HELD_GAP;
            assertTrue(worth > held, "tempo " + tempo + ": " + worth + " against " + held);
            assertTrue(worth <= held + 2, "tempo " + tempo + " pays too much: " + worth);
        }
    }

    @Test
    void skillWidensTheWindow() {
        assertEquals(3, Cadence.window(1));
        assertEquals(4, Cadence.window(30));
        assertEquals(5, Cadence.window(99));
        assertEquals(Hit.LATE, Cadence.hit(TEMPO + 5, TEMPO, 3));
        assertEquals(Hit.GOOD, Cadence.hit(TEMPO + 5, TEMPO, 5));
    }

    @Test
    void aHeldButtonIsNeverInTimeInAnyPhrase() {
        for (Phrase phrase : Phrase.values()) for (int beat = 0; beat < phrase.beats(); beat++) {
            for (int gap = 0; gap <= Cadence.HELD_GAP; gap++) {
                assertEquals(Hit.RUSHED, Cadence.hit(gap, phrase.gap(beat, TEMPO), Cadence.window(99)), phrase + " beat " + beat);
            }
        }
    }

    @Test
    void everyPhraseTakesAboutAsLongAsAnEvenBeat() {
        for (Phrase phrase : Phrase.values()) for (int tempo : new int[] {12, 14, 15}) {
            int ticks = 0;
            for (int beat = 0; beat < phrase.beats(); beat++) ticks += phrase.gap(beat, tempo);
            assertEquals(tempo * phrase.beats(), ticks, 2.0, phrase + " at " + tempo);
        }
    }

    @Test
    void aPhraseInTimeEndsInAFlourishAndAMissedBeatStartsItAgain() {
        for (Phrase phrase : Phrase.values()) {
            Cadence c = new Cadence(0, 0);
            long now = 0;
            for (int beat = 0; beat < phrase.beats(); beat++) {
                now += phrase.gap(beat, TEMPO);
                assertEquals(beat == phrase.beats() - 1, c.flourish(now, TEMPO, Cadence.WINDOW, phrase), phrase + " beat " + beat);
                c = c.stroke(now, TEMPO, Cadence.WINDOW, phrase);
            }
            assertEquals(0, c.beat());
        }
        Cadence third = new Cadence(4, 0, 2);
        assertEquals(0, third.stroke(2, TEMPO, Cadence.WINDOW, Phrase.HAMMER).beat());
        assertFalse(third.flourish(Phrase.HAMMER.gap(2, TEMPO), TEMPO, Cadence.WINDOW, Phrase.HAMMER));
    }
}

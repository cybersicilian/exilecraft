package com.cybersicilian.exile.rules.bestiary;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.bestiary.BestiaryEntry.Field;
import java.util.List;
import org.junit.jupiter.api.Test;

class StudyTrackTest {
    private static final BestiaryEntry RING = BestiaryEntry.parse(BestiaryEntryTest.RING);

    @Test
    void theNextUnlockAndHowNearItIs() {
        StudyTrack t = StudyTrack.of(RING, 4, 0, false);   // unlocks at 1, 2, 3, 5, 8
        assertEquals(3, t.reached());
        assertEquals(5, t.next().orElseThrow().at());
        assertTrue(t.next().orElseThrow().reveals().contains(Field.WEAKNESSES));
        assertEquals(0.5, t.nextFilled(), 1e-9);   // 4 is half way from 3 to 5
        assertEquals(1, t.filled(0), 1e-9);
        assertEquals(0, t.filled(4), 1e-9);
        assertEquals(8, t.unlock(Field.LORE).orElseThrow().at());
    }

    @Test
    void aFullPageHasNoNextUnlock() {
        StudyTrack t = StudyTrack.of(RING, 20, 0, false);
        assertTrue(t.complete());
        assertTrue(t.next().isEmpty());
        assertEquals(1, t.nextFilled(), 1e-9);
    }

    @Test
    void progressRunsFromTheBareSketchToTheFullPage() {   // unlocks at 1, 2, 3, 5, 8
        assertEquals(0, StudyTrack.of(RING, 0, 0, false).progress(), 1e-9);
        assertEquals(0, StudyTrack.of(RING, 1, 0, false).progress(), 1e-9);
        assertEquals(3 / 7.0, StudyTrack.of(RING, 4, 0, false).progress(), 1e-9);
        assertEquals(1, StudyTrack.of(RING, 8, 0, false).progress(), 1e-9);
        assertEquals(1, StudyTrack.of(RING, 30, 0, false).progress(), 1e-9);
        assertEquals(1, StudyTrack.of(RING, 1, 0, true).progress(), 1e-9);   // one study shows everything
        double last = -1;
        for (int n = 0; n <= 10; n++) {
            double now = StudyTrack.of(RING, n, 0, false).progress();
            assertTrue(now >= last, "never falls back at " + n);
            last = now;
        }
    }

    @Test
    void aPageNeverStudiedStartsAtTheFirstUnlock() {
        StudyTrack t = StudyTrack.of(RING, 0, 0, false);
        assertEquals(0, t.reached());
        assertEquals(1, t.next().orElseThrow().at());
        assertEquals(0, t.nextFilled(), 1e-9);
    }

    @Test
    void itAgreesWithTheStagesAtEveryStudyCountAndSpeed() {
        for (double fill : List.of(0.0, 0.1, 0.25, 0.5)) {
            for (int n = 0; n <= 12; n++) {
                assertEquals(RING.stageReached(n, fill, false), StudyTrack.of(RING, n, fill, false).reached(), n + " at " + fill);
            }
        }
        assertEquals(RING.stageReached(1, 0, true), StudyTrack.of(RING, 1, 0, true).reached());
        assertEquals(0, StudyTrack.of(RING, 0, 0, true).reached());
    }
}

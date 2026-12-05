package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.Aesthetics.Aspect;
import com.cybersicilian.exile.rules.Aesthetics.Grade;
import java.util.List;
import org.junit.jupiter.api.Test;

class AestheticsTest {
    private static RoomScore room(double size, double light, double finish, double litter, RoomScore.Part... parts) {
        return new RoomScore(0, 0, size, light, finish, litter, List.of(parts));
    }

    private static RoomScore.Part part(String category, double value) { return new RoomScore.Part(category, 1, value, 0, null); }

    @Test
    void decorationSetsTheGradeItCountsForAndHowHighAJudgeMayGo() {
        assertEquals(Grade.BARE, Aesthetics.counted(0));
        assertEquals(Grade.PLEASANT, Aesthetics.counted(6));
        assertEquals(Grade.PLEASANT, Aesthetics.counted(9.9));
        assertEquals(Grade.SPLENDID, Aesthetics.counted(80));
        assertTrue(Aesthetics.allowed(0).contains(Grade.HANDSOME));
        assertFalse(Aesthetics.allowed(0).contains(Grade.BEAUTIFUL), "no picture makes a room with nothing in it beautiful");
        assertTrue(Aesthetics.allowed(7).contains(Grade.SPLENDID));
    }

    @Test
    void anAssessmentFallsWithTheDecorationAndNeverRisesOnItsOwn() {
        assertEquals(10, Aesthetics.worth(Grade.HANDSOME, 8, 8), 1e-9);
        assertEquals(5, Aesthetics.worth(Grade.HANDSOME, 8, 4), 1e-9);
        assertEquals(10, Aesthetics.worth(Grade.HANDSOME, 8, 30), 1e-9);
        assertEquals(3, Aesthetics.worth(Grade.PLAIN, 0, 5), 1e-9);
    }

    @Test
    void assessedLooksReplaceTheCountAndLitterStillComesOffThem() {
        RoomScore r = room(1, 1, 1, 1, part("bed", 6), part("picture", 2));
        assertEquals(2, r.looks(), 1e-9);
        assertEquals(0, r.assessed(0).aesthetics(), 1e-9);
        assertEquals(6 - HomeScore.GARBAGE_PENALTY, r.assessed(0).quality(), 1e-9);
        assertEquals(10 - HomeScore.GARBAGE_PENALTY, r.assessed(10).aesthetics(), 1e-9);
        assertEquals(6, r.assessed(10).quality(), 1e-9);
    }

    @Test
    void withoutAJudgeTheWeakestSideIsFaulted() {
        assertEquals(Aspect.WALLS, Aesthetics.byRule(room(1, 1, RoomScore.BARE_FINISH, 0, part("picture", 6), part("bed", 20))).fault());
        assertEquals(Aspect.DECORATION, Aesthetics.byRule(room(1.25, 1, 1, 0, part("bed", 20))).fault());
        assertEquals(Aspect.TIDINESS, Aesthetics.byRule(room(1.25, 1, 1, 2, part("bed", 20), part("picture", 9))).fault());
        Aesthetics.Verdict fine = Aesthetics.byRule(room(1.25, 1, 1, 0, part("bed", 30), part("picture", 15)));
        assertEquals(Grade.BEAUTIFUL, fine.grade());
        assertEquals(Aspect.DECORATION, fine.praise());
    }
}

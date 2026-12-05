package com.cybersicilian.exile.rules.story;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** #1718: one pace over people's doings. A rest after a blow, a longer one after a peak, a rise in a long quiet. */
class PacingTest {
    private static final Pacing PACE = Pacing.defaults();
    private static final Pacing.Config C = Pacing.Config.defaults();
    private static final int YEAR = 168;

    private static Tension days(Tension t, int n) {
        for (int i = 0; i < n; i++) t = PACE.seen(t, t.lastDay() == Tension.NO_DAY ? 0 : t.lastDay() + 1);
        return t;
    }

    @Test
    void whatAlwaysWantsToComeRisesPeaksAndRests() {
        Tension t = PACE.fresh();
        List<Integer> came = new ArrayList<>();
        for (int day = 1; day <= 41; day++) {
            t = PACE.seen(t, day);
            if (!PACE.may(t, Blow.RAID)) continue;
            t = PACE.blow(t, Blow.RAID, "band" + day);
            came.add(day);
        }
        assertEquals(List.of(5, 10, 20, 25, 35, 40), came, "a rest of 5 after a blow, of 10 after the second");
    }

    @Test
    void aYearKeepsItsRests() {
        for (long seed = 1; seed <= 20; seed++) {
            Random rng = new Random(seed);
            Tension t = PACE.fresh();
            int until = C.rest(), blows = 0, worlds = 0, heldInRest = 0;
            for (int day = 1; day <= YEAR; day++) {
                t = PACE.seen(t, day);
                boolean struck = false;
                // The world first: a storm or a beast comes whenever it comes, rest or not.
                for (Blow b : new Blow[] {Blow.DISASTER, Blow.BEAST}) {
                    if (rng.nextDouble() >= 0.03) continue;
                    assertTrue(PACE.may(t, b), "the world is never held");
                    t = PACE.blow(t, b, b + "" + day);
                    until = Math.max(until, t.restUntil());
                    worlds++;
                    struck = true;
                }
                for (Blow b : new Blow[] {Blow.PLOT, Blow.INVASION, Blow.RAID}) {
                    if (rng.nextDouble() >= PACE.odds(t, 0.3, 1)) continue;
                    if (!PACE.may(t, b)) {
                        heldInRest++;
                        continue;
                    }
                    assertTrue(day >= until, "seed " + seed + ": " + b + " on day " + day + " in a rest until " + until);
                    assertFalse(struck, "two loud things on one day");
                    t = PACE.blow(t, b, b + "" + day);
                    until = t.restUntil();
                    blows++;
                    struck = true;
                }
            }
            assertTrue(blows >= 8 && blows <= YEAR / 7, "seed " + seed + ": " + blows + " blows");
            assertTrue(worlds > 0 && heldInRest > 0, "seed " + seed + " shows both");
        }
    }

    @Test
    void aLongQuietEndsByItself() {
        Tension t = days(PACE.fresh(), C.rest());
        assertEquals(0.2, PACE.odds(t, 0.2, 1), 1e-9, "the rest is over, the rise begins");
        assertEquals(0.22, PACE.odds(days(t, 1), 0.2, 1), 1e-9);
        assertEquals(0.3, PACE.odds(days(t, 5), 0.2, 1), 1e-9, "half again");
        assertEquals(0.3, PACE.odds(days(t, 60), 0.2, 1), 1e-9, "and no more");
        assertEquals(0.25, PACE.odds(days(t, 60), 0.2, 0.25), 1e-9, "never past its own cap");
        assertEquals(1, PACE.odds(days(t, 5), 2 / 3.0, 1), 1e-9, "what wants to come two days in three comes in the rise");
        assertEquals(0, PACE.odds(days(t, 60), 0, 1), 1e-9, "the pace adds nothing of its own");
    }

    @Test
    void aHeraldIsKeptAndCountsOnce() {
        Tension t = days(PACE.fresh(), 8);
        Tension heralded = PACE.blow(t, Blow.INVASION, "hollowed_muster");
        Tension night = PACE.blow(days(heralded, 1), Blow.INVASION, "hollowed_muster");
        Tension over = PACE.blow(days(night, 2), Blow.INVASION, "hollowed_muster");
        assertEquals(8, over.first(), "one trouble, from its herald");
        assertEquals(11 + C.rest(), over.restUntil(), "the rest starts when it ends");
        assertFalse(PACE.may(days(heralded, 1), Blow.RAID), "nothing else joins it");
        // The same invasion after its rest is a new one, and a second blow within the window is a peak.
        Tension again = PACE.blow(days(over, C.rest()), Blow.INVASION, "hollowed_muster");
        assertEquals(again.seen() + C.longRest(), again.restUntil());
    }

    @Test
    void theWorldCountsThoughNothingHoldsIt() {
        Tension t = PACE.blow(days(PACE.fresh(), 8), Blow.RAID, "a");
        assertTrue(PACE.may(t, Blow.DISASTER) && PACE.may(t, Blow.BEAST));
        Tension flooded = PACE.blow(days(t, 2), Blow.DISASTER, "flood");
        assertEquals(10 + C.longRest(), flooded.restUntil(), "a storm on the heels of a raid is a peak");
        assertFalse(PACE.may(days(flooded, 9), Blow.RAID));
        assertTrue(PACE.may(days(flooded, 10), Blow.RAID));
    }

    @Test
    void inARestOnlyKindnessAndNewsCome() {
        Tension t = PACE.blow(days(PACE.fresh(), 8), Blow.RAID, "a");
        assertTrue(PACE.may(t, Tone.KINDNESS) && PACE.may(t, Tone.NEWS));
        assertFalse(PACE.may(t, Tone.TROUBLE) || PACE.may(t, Tone.THREAT));
        Tension rested = days(t, C.rest());
        for (Tone tone : Tone.values()) assertTrue(PACE.may(rested, tone));
        assertFalse(PACE.kindnessFirst(rested));
        assertTrue(PACE.kindnessFirst(PACE.hurt(rested, 0.2)));
    }

    @Test
    void hurtEasesAndHeals() {
        Tension t = PACE.hurt(days(PACE.fresh(), 8), 1);
        assertEquals(50, PACE.ease(t, 100), 1e-9, "a sacked town draws half");
        assertEquals(75, PACE.ease(days(t, C.healDays() / 2), 100), 1e-9);
        assertEquals(100, PACE.ease(days(t, C.healDays()), 100), 1e-9);
        Tension helped = PACE.relieved(t);
        assertEquals(100, PACE.ease(days(helped, C.healDays() / 2), 100), 1e-9, "relief heals it twice as fast");
        assertFalse(days(helped, C.healDays()).relieved());
        assertEquals(1, PACE.hurt(t, 1).hurt(), 1e-9);
        assertFalse(PACE.hurt(helped, 0.1).relieved(), "a new hurt waits for its own relief");
    }

    @Test
    void onlySeenDaysCount() {
        Tension t = PACE.seen(PACE.fresh(), 3);
        assertEquals(1, PACE.seen(PACE.seen(t, 3), 3).seen(), "a day counts once");
        Tension away = PACE.seen(t, 400);
        assertEquals(2, away.seen(), "a year away is one day");
        assertFalse(PACE.may(away, Blow.RAID), "nobody comes home to a world wound up");
    }
}

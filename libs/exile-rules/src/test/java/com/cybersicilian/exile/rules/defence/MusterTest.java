package com.cybersicilian.exile.rules.defence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;

class MusterTest {
    static final Muster.Kind FIGHTER = new Muster.Kind("t:fighter", RaidRole.FIGHTER, 1, 0);
    static final Muster.Kind ARCHER = new Muster.Kind("t:archer", RaidRole.RANGED, 1, 0);
    static final Muster.Kind SHIELD = new Muster.Kind("t:shield", RaidRole.SHIELD, 2, 0);
    static final Muster.Kind BREACHER = new Muster.Kind("t:breacher", RaidRole.BREACHER, 2, 0);
    static final Muster.Kind CLIMBER = new Muster.Kind("t:climber", RaidRole.CLIMBER, 2, 0);
    static final Muster.Kind SAPPER = new Muster.Kind("t:sapper", RaidRole.SAPPER, 3, 2);
    static final List<Muster.Kind> ROSTER = List.of(FIGHTER, ARCHER, SHIELD, BREACHER, CLIMBER, SAPPER);

    /** A stone wall three high with no lip and no footing: open to climbers and sappers, closed to breachers. */
    static final Front LIPLESS = new Front(3, true, false, 0, 0);
    /** A stone wall three high with a lip and a deep footing: answers breachers, climbers and sappers. */
    static final Front ANSWERED = new Front(3, true, true, Front.DEEP, 0);
    static final Front SOFT = new Front(2, false, true, Front.DEEP, 0);

    @Test
    void aBandMustersOnTheSideTheTownIsLeastReadyFor() {
        Map<RaidRole, Integer> climbers = Map.of(RaidRole.CLIMBER, 4, RaidRole.FIGHTER, 2);
        List<Front> fronts = new java.util.ArrayList<>(all(ANSWERED));
        fronts.set(5, LIPLESS);
        assertEquals(5, Approach.weakest(fronts, climbers), "climbers muster facing the lipless stretch");
        Map<RaidRole, Integer> biters = Map.of(RaidRole.FIGHTER, 6, RaidRole.ERUPTER, 2);
        List<Front> guns = new java.util.ArrayList<>(all(Front.OPEN.withGuns(2)));
        guns.set(2, Front.OPEN);
        assertEquals(2, Approach.weakest(guns, biters), "a biter band comes where no gun reaches");
        assertEquals(-1, Approach.weakest(all(ANSWERED), climbers), "where every side is alike the band keeps its own");
        assertEquals(-1, Approach.weakest(List.of(), climbers), "an unread edge chooses nothing");
    }

    static List<Front> all(Front f) {
        return Collections.nCopies(Approach.SIDES, f);
    }

    static int points(List<Muster.Pick> picks, RaidRole role) {
        return picks.stream().filter(p -> p.kind().role() == role).mapToInt(Muster.Pick::cost).sum();
    }

    static int count(List<Muster.Pick> picks, Muster.Kind k) {
        return picks.stream().filter(p -> p.kind().equals(k)).mapToInt(Muster.Pick::count).sum();
    }

    static List<Muster.Pick> muster(int budget, List<Front> fronts, long seed) {
        return Muster.compose(budget, ROSTER, 5, Set.of(), fronts, new Random(seed));
    }

    // --- weak points ---

    @Test
    void eachRolePullsTowardTheStretchThatDoesntAnswerIt() {
        assertEquals(0, WeakPoints.pull(RaidRole.BREACHER, LIPLESS), "stone holds");
        assertEquals(1, WeakPoints.pull(RaidRole.BREACHER, SOFT));
        assertEquals(1, WeakPoints.pull(RaidRole.CLIMBER, LIPLESS));
        assertEquals(0, WeakPoints.pull(RaidRole.CLIMBER, ANSWERED), "a lip stops climbers");
        assertEquals(1, WeakPoints.pull(RaidRole.SAPPER, LIPLESS));
        assertEquals(0, WeakPoints.pull(RaidRole.SAPPER, ANSWERED), "three blocks of footing stop sappers");
        assertTrue(WeakPoints.pull(RaidRole.SAPPER, new Front(3, true, true, 1, 0)) > 0.5);
        assertTrue(WeakPoints.pull(RaidRole.FIGHTER, Front.OPEN) > WeakPoints.pull(RaidRole.FIGHTER, ANSWERED),
                "fighters go where they can walk in");
        assertTrue(WeakPoints.pull(RaidRole.FIGHTER, Front.OPEN) > WeakPoints.pull(RaidRole.FIGHTER, Front.OPEN.withGuns(2)),
                "and where the fewest guns reach");
        assertEquals(0, WeakPoints.pull(RaidRole.SHIELD, Front.OPEN), "no guns, no need for shields");
        assertTrue(WeakPoints.pull(RaidRole.SHIELD, ANSWERED.withGuns(4)) > 0.5);
        assertEquals(WeakPoints.UNREAD, WeakPoints.pull(RaidRole.THIEF, ANSWERED), "a thief's answer isn't on the wall");
        assertEquals(WeakPoints.NOTHING_TO_WORK, WeakPoints.pull(RaidRole.CLIMBER, Front.OPEN), "nothing to climb");
    }

    @Test
    void aTownIsAsOpenAsItsWeakestStretch() {
        List<Front> one = new java.util.ArrayList<>(all(ANSWERED));
        one.set(5, LIPLESS);
        assertEquals(1, WeakPoints.openness(RaidRole.CLIMBER, one));
        assertEquals(5, WeakPoints.worst(RaidRole.CLIMBER, one));
        assertEquals(0, WeakPoints.openness(RaidRole.CLIMBER, all(ANSWERED)));
        assertEquals(WeakPoints.UNREAD, WeakPoints.openness(RaidRole.CLIMBER, List.of()), "an unread edge");
        assertEquals(-1, WeakPoints.worst(RaidRole.CLIMBER, List.of()));
    }

    // --- the muster ---

    @Test
    void aWaveSpendsItsWholeBudgetAndNoMore() {
        for (int budget = 1; budget <= 60; budget++) {
            for (long seed = 0; seed < 5; seed++) {
                for (List<Front> fronts : List.of(all(LIPLESS), all(ANSWERED), all(Front.OPEN), List.<Front>of())) {
                    int spent = muster(budget, fronts, seed).stream().mapToInt(Muster.Pick::cost).sum();
                    assertEquals(budget, spent, "the line's one-point fighters fill every last point");
                }
            }
        }
    }

    @Test
    void theLineKeepsItsCoreAndNoSpecialistPassesItsCap() {
        for (int budget = 10; budget <= 80; budget += 7) {
            for (List<Front> fronts : List.of(all(LIPLESS), all(SOFT), all(Front.OPEN))) {
                List<Muster.Pick> picks = muster(budget, fronts, budget);
                int line = points(picks, RaidRole.FIGHTER) + points(picks, RaidRole.RANGED) + points(picks, RaidRole.SHIELD);
                assertTrue(line >= Math.floor(Muster.CORE * budget), "line " + line + " of " + budget);
                for (RaidRole r : List.of(RaidRole.BREACHER, RaidRole.CLIMBER, RaidRole.SAPPER)) {
                    assertTrue(points(picks, r) <= Muster.CAP * budget, r + " took " + points(picks, r) + " of " + budget);
                }
            }
        }
    }

    @Test
    void climbersComeWhereTheWallHasNoLipAndTrickleWhereItDoes() {
        int open = count(muster(40, all(LIPLESS), 7), CLIMBER);
        int answered = count(muster(40, all(ANSWERED), 7), CLIMBER);
        assertTrue(open > answered, open + " climbers at a lipless wall, " + answered + " at a lipped one");
        assertTrue(open >= 4);
        List<Front> oneGap = new java.util.ArrayList<>(all(ANSWERED));
        oneGap.set(2, LIPLESS);
        assertEquals(open, count(muster(40, oneGap, 7), CLIMBER), "one lipless stretch is enough to bring them");
        assertTrue(count(muster(40, all(SOFT), 7), BREACHER) > count(muster(40, all(LIPLESS), 7), BREACHER),
                "breachers come for a soft wall and only trickle at stone");
    }

    @Test
    void shieldsAreBroughtWhereTheGunsAre() {
        int bare = count(muster(40, all(ANSWERED), 3), SHIELD);
        int guarded = count(muster(40, all(ANSWERED.withGuns(4)), 3), SHIELD);
        assertTrue(guarded > bare, guarded + " shields against guns, " + bare + " without");
    }

    @Test
    void onlyNamedRolesAndKindsWhoseActHasComeMarch() {
        Set<RaidRole> named = EnumSet.of(RaidRole.FIGHTER, RaidRole.CLIMBER, RaidRole.SAPPER);
        List<Muster.Pick> early = Muster.compose(30, ROSTER, 1, named, all(LIPLESS), new Random(1));
        assertEquals(EnumSet.of(RaidRole.FIGHTER, RaidRole.CLIMBER), Muster.roles(early), "sappers join at act 2");
        List<Muster.Pick> later = Muster.compose(30, ROSTER, 2, named, all(LIPLESS), new Random(1));
        assertEquals(named, Muster.roles(later));
        assertTrue(Muster.compose(30, ROSTER, 5, EnumSet.of(RaidRole.THIEF), all(LIPLESS), new Random(1)).isEmpty(),
                "a role nobody in the roster plays brings nobody");
        assertTrue(Muster.compose(0, ROSTER, 5, Set.of(), all(LIPLESS), new Random(1)).isEmpty());
    }

    @Test
    void theSameSeedMustersTheSameWave() {
        assertEquals(muster(37, all(SOFT), 11), muster(37, all(SOFT), 11));
    }

    @Test
    void aForceWithNoLineSpendsAllOnItsSpecialists() {
        Muster.Kind lander = new Muster.Kind("t:drowned", RaidRole.LANDER, 1, 0);
        Muster.Kind soul = new Muster.Kind("t:soul", RaidRole.LANDER, 2, 0);
        List<Muster.Pick> picks = Muster.compose(25, List.of(lander, soul), 0, Set.of(), all(Front.OPEN), new Random(4));
        assertEquals(25, picks.stream().mapToInt(Muster.Pick::cost).sum(), "no cap without a line to take the rest");
    }

    @Test
    void theBudgetGrowsWithPlayersAndRepeats() {
        assertEquals(10, Muster.budget(10, 1, 0));
        assertEquals(15, Muster.budget(10, 2, 0));
        assertEquals(30, Muster.budget(10, 9, 0), "three times at most");
        assertEquals(13, Muster.budget(10, 1, 1));
        assertEquals(Muster.budget(10, 1, Muster.MAX_STEPS), Muster.budget(10, 1, 9), "three steps at most");
        assertEquals(10, Muster.budget(10, 0, -1), "nobody watching counts as one; no negative steps");
        assertThrows(IllegalArgumentException.class, () -> new Muster.Kind("t:x", RaidRole.FIGHTER, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> RaidRole.parse("dancer"));
        assertEquals(RaidRole.CLIMBER, RaidRole.parse(" Climber "));
    }

    // --- the approach ---

    @Test
    void withNothingToChooseWavesTurnThreeEighthsEachTime() {
        int last = 0;
        int[] sides = new int[Approach.SIDES];
        Map<RaidRole, Integer> fighters = Map.of(RaidRole.FIGHTER, 10);
        for (int w = 1; w < Approach.SIDES; w++) {
            last = Approach.side(w, last, all(Front.OPEN), fighters);
            sides[w] = last;
        }
        assertEquals(List.of(3, 6, 1, 4, 7, 2, 5), java.util.Arrays.stream(sides).skip(1).boxed().toList());
        assertEquals(3, Approach.side(1, 0, List.of(), fighters), "an unread edge turns the same way");
        assertEquals(0, Approach.side(0, 5, all(LIPLESS), fighters), "the first wave keeps the herald's side");
        assertEquals(Math.PI * 3 / 4, Approach.angle(0, 3), 1e-9);
        assertEquals(1.0 + Math.PI / 4, Approach.angle(1.0, 9), 1e-9);
    }

    @Test
    void aWaveStrikesTheStretchItsRolesFindOpenButNeverTheSameTwice() {
        List<Front> fronts = new java.util.ArrayList<>(all(ANSWERED));
        fronts.set(5, LIPLESS);
        Map<RaidRole, Integer> climbers = new EnumMap<>(Map.of(RaidRole.FIGHTER, 10, RaidRole.CLIMBER, 8));
        assertEquals(5, Approach.side(1, 0, fronts, climbers));
        assertTrue(Approach.side(2, 5, fronts, climbers) != 5, "the next wave comes from another side");
        fronts.set(1, Front.OPEN.withGuns(3));
        fronts.set(6, Front.OPEN);
        assertEquals(6, Approach.side(1, 0, fronts, Map.of(RaidRole.FIGHTER, 10)), "fighters walk in where no gun reaches");
        assertEquals(WeakPoints.UNREAD, Approach.pull(Map.of(), ANSWERED));
        assertFalse(Approach.pull(climbers, ANSWERED) > Approach.pull(climbers, LIPLESS));
    }
}

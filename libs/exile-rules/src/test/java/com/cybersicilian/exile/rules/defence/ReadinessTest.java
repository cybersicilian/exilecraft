package com.cybersicilian.exile.rules.defence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.defence.Readiness.Answer;
import com.cybersicilian.exile.rules.defence.Readiness.Line;
import com.cybersicilian.exile.rules.defence.Readiness.Need;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ReadinessTest {
    /** A stone wall with a lip, deep footing and one gun: answers every wall-read role. */
    static final Front SOUND = new Front(4, true, true, Front.DEEP, 1);
    static final Front LIPLESS = new Front(4, true, false, Front.DEEP, 1);
    static final Front SOFT = new Front(4, false, true, Front.DEEP, 1);

    static List<Front> ring(Front all) {
        return new ArrayList<>(Collections.nCopies(Approach.SIDES, all));
    }

    static Readiness.Town town(List<Front> fronts, int side, Set<RaidRole> named, int dry, int repairs) {
        return new Readiness.Town(fronts, side, named, 0, 0, dry, repairs, 2, 2, true);
    }

    @Test
    void eachRoleHasOneAnswer() {
        assertEquals(Answer.LIP, Readiness.answer(RaidRole.CLIMBER));
        assertEquals(Answer.FOOTING, Readiness.answer(RaidRole.SAPPER));
        assertEquals(Answer.STRONGBOX, Readiness.answer(RaidRole.THIEF));
        assertEquals(Answer.STONE_ROOF, Readiness.answer(RaidRole.ARSONIST));
        for (RaidRole r : RaidRole.values()) if (r.line()) assertEquals(Answer.GUNS, Readiness.answer(r), r + " is the line");
    }

    @Test
    void aDryTurretAndAnOpenEastWallRankFirst() {
        List<Front> fronts = ring(SOUND);
        fronts.set(0, Front.OPEN); // the east side, where the herald said they come: no wall and no gun
        List<Line> lines = Readiness.lines(town(fronts, 0, EnumSet.of(RaidRole.FIGHTER, RaidRole.CLIMBER), 1, 3));
        assertEquals(Need.ANSWER, lines.get(0).need());
        assertEquals(Answer.GUNS, lines.get(0).answer());
        assertEquals(0, lines.get(0).stretch(), "look at the east side");
        assertEquals(Need.DRY_TURRETS, lines.get(1).need());
        assertEquals(Need.REPAIRS, lines.get(2).need());
        Line climbers = lines.get(lines.size() - 1);
        assertEquals(Answer.LIP, climbers.answer());
        assertTrue(climbers.met(), "every wall has its lip: ticked, last");
    }

    @Test
    void theListNamesWhatEachHeraldedRoleLacks() {
        List<Front> fronts = ring(SOUND);
        fronts.set(3, LIPLESS);
        fronts.set(5, LIPLESS);
        fronts.set(6, SOFT);
        Readiness.Town t = new Readiness.Town(fronts, 1, EnumSet.of(RaidRole.CLIMBER, RaidRole.BREACHER, RaidRole.THIEF,
                RaidRole.ARSONIST, RaidRole.LANDER), 4, 12, 0, 0, 1, 2, false);
        List<Line> lines = Readiness.lines(t);
        assertEquals(2, find(lines, Answer.LIP).count());
        assertEquals(3, find(lines, Answer.LIP).stretch(), "the first of the lipless stretches");
        assertEquals(1, find(lines, Answer.HARD_WALL).count());
        assertEquals(4, find(lines, Answer.STRONGBOX).count());
        assertEquals(12, find(lines, Answer.STONE_ROOF).count());
        assertEquals(Readiness.UNREAD, find(lines, Answer.SEA_WALL).count(), "the shore isn't read yet");
        assertFalse(find(lines, Answer.SEA_WALL).met());
        assertTrue(lines.stream().anyMatch(l -> l.need() == Need.GUARDS && l.count() == 1));
        assertEquals(Need.RALLY, lines.get(lines.size() - 1).need());
    }

    @Test
    void beforeAHeraldEveryWallAnswerIsListed() {
        List<Line> lines = Readiness.lines(town(ring(SOUND), -1, Set.of(), 0, 0));
        assertEquals(4, lines.size());
        assertTrue(lines.stream().allMatch(l -> l.answer().onWall() && l.met()));
        assertEquals(List.of(RaidRole.FIGHTER, RaidRole.RANGED, RaidRole.SHIELD, RaidRole.FLIER), find(lines, Answer.GUNS).roles(),
                "the line and fliers share one line");
    }

    @Test
    void aListeningDrumAnswersSappersOnAShallowStretch() {
        Front shallow = new Front(4, true, true, 0, 1);
        Front drummed = new Front(4, true, true, 0, 1, true);
        List<Front> fronts = ring(SOUND);
        fronts.set(2, shallow);
        fronts.set(5, drummed);
        Line sappers = find(Readiness.lines(town(fronts, -1, EnumSet.of(RaidRole.SAPPER), 0, 0)), Answer.FOOTING);
        assertEquals(1, sappers.count(), "only the undrummed shallow stretch lacks its answer");
        assertEquals(2, sappers.stretch());
        assertEquals(0, WeakPoints.pull(RaidRole.SAPPER, drummed), 1e-9, "a sapper shuns a stretch a drum hears");
        assertTrue(WeakPoints.pull(RaidRole.SAPPER, shallow) > Readiness.OPEN);
        assertEquals(List.of(), Readiness.open(drummed, List.of(RaidRole.SAPPER)));
    }

    @Test
    void theShoreTheGroundAndTheStandOffsShowCounts() {
        Readiness.Town t = new Readiness.Town(ring(SOUND), 0, EnumSet.of(RaidRole.LANDER, RaidRole.ERUPTER, RaidRole.BOMBARD),
                0, 0, 3, 140, 0, 0, 0, 2, 2, true);
        List<Line> lines = Readiness.lines(t);
        assertEquals(3, find(lines, Answer.SEA_WALL).count());
        assertEquals(140, find(lines, Answer.FLOOR).count());
        assertEquals(0, find(lines, Answer.SORTIE).count());
        assertTrue(find(lines, Answer.SORTIE).met(), "a gun reaches every stand-off: ticked");
        assertFalse(find(lines, Answer.SEA_WALL).met());
    }

    @Test
    void anUnreadEdgeListsNoWallCounts() {
        List<Line> lines = Readiness.lines(town(List.of(), -1, EnumSet.of(RaidRole.CLIMBER), 0, 0));
        assertEquals(Readiness.UNREAD, find(lines, Answer.LIP).count());
        assertEquals(-1, find(lines, Answer.LIP).stretch());
    }

    @Test
    void theLayerMarksTheRolesAStretchIsOpenTo() {
        assertEquals(List.of(RaidRole.CLIMBER), Readiness.open(LIPLESS, List.of(RaidRole.CLIMBER, RaidRole.SAPPER, RaidRole.THIEF)));
        assertEquals(List.of(RaidRole.FIGHTER), Readiness.open(Front.OPEN, List.of(RaidRole.FIGHTER, RaidRole.BREACHER)));
        assertEquals(List.of(), Readiness.open(SOUND, List.of(RaidRole.values())), "a sound, gunned wall is open to no one");
    }

    private static Line find(List<Line> lines, Answer a) {
        return lines.stream().filter(l -> l.answer() == a).findFirst().orElseThrow(() -> new AssertionError("no line for " + a));
    }
}

package com.cybersicilian.exile.rules.boss;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.boss.TrainPath.Point;
import com.cybersicilian.exile.rules.boss.TrainSet.Doing;
import com.cybersicilian.exile.rules.boss.TrainSet.Event;
import com.cybersicilian.exile.rules.boss.TrainSet.Piece;
import java.util.List;
import org.junit.jupiter.api.Test;

/** #3078: every piece under one bar. A short piece stalls and burns out; a long one turns out a new head. */
class TrainSetTest {
    private static TrainSet whole(boolean dissonant, boolean hollow) {
        TrainPath path = new TrainPath(TrainRules.WHOLE);
        path.lay(new Point(0.0, 64.0, 0.0), 1.0, 0.0, 0.0);
        return new TrainSet(path, dissonant, hollow);
    }

    private static void run(TrainSet set, int ticks, int players) {
        for (int i = 0; i < ticks; i++) set.tick(players);
    }

    @Test
    void shutPinsTakeNothingAndOpenOnesBreak() {
        TrainSet set = whole(false, false);
        Piece train = set.pieces().get(0);
        assertFalse(set.open(train, 88, false), "a straight train's couplings are shut");
        assertTrue(set.hitPins(train, 88, 1.0, 0.03, false).isEmpty());
        assertEquals(1, set.pieces().size());
        assertTrue(set.hitPins(train, 88, 0.02, 0.03, true).isEmpty(), "two of three per cent");
        List<Event> cut = set.hitPins(train, 88, 0.01, 0.03, true);
        assertEquals(Event.Kind.CUT, cut.get(0).kind());
        assertEquals(2, set.pieces().size());
    }

    @Test
    void scaledPinsCarryTheirOwnWarningBands() {
        TrainSet set = whole(false, false);
        Piece head = set.pieces().get(0);
        set.hitPins(head, 55, 0.005, 0.015, true);
        assertEquals(1, head.wear(55));
        set.hitPins(head, 55, 0.005, 0.015, true);
        set.hitPins(head, 54, 0.010, 0.030, true);
        assertEquals(2, head.wear(55));
        assertEquals(1, head.wear(54));
        set.cut(head, 49);
        Piece rear = set.pieces().get(1);
        assertEquals(2, rear.wear(5));
        assertEquals(1, rear.wear(4));
        assertEquals(Event.Kind.CUT, set.hitPins(rear, 5, 0.005, 0.015, true).get(0).kind());
    }

    @Test
    void damageMovesWithItsCouplingAcrossACutButNotOntoANewPin() {
        TrainSet set = whole(false, false);
        Piece head = set.pieces().get(0);
        assertTrue(set.hitPins(head, 88, 0.00999, TrainRules.PIN_SHARE, true).isEmpty());
        assertEquals(0, head.wear(88));
        set.hitPins(head, 88, 0.00002, TrainRules.PIN_SHARE, true);
        assertEquals(1, head.wear(88));
        set.hitPins(head, 87, 0.01, TrainRules.PIN_SHARE, true);
        assertEquals(1, head.wear(87));
        set.hitPins(head, 87, 0.01, TrainRules.PIN_SHARE, false);
        assertEquals(1, head.wear(87), "shut pins do not take another blow");
        set.hitPins(head, 87, 0.01, TrainRules.PIN_SHARE, true);
        assertEquals(2, head.wear(87));
        set.hitPins(head, 4, 0.02, TrainRules.PIN_SHARE, true);
        set.cut(head, 49);
        Piece rear = set.pieces().get(1);
        assertEquals(2, head.wear(4));
        assertEquals(0, head.wear(87));
        assertEquals(2, rear.wear(37));
        assertEquals(1, rear.wear(38));
        assertTrue(set.join(head, 1));
        assertEquals(0, head.wear(49));
        assertEquals(0, head.wear(-1));
    }

    @Test
    void anAmberCutBurnsElevenCarsOffTheBar() {
        TrainSet set = whole(false, false);
        Piece train = set.pieces().get(0);
        assertTrue(set.amber(train, 88));
        set.cut(train, 88);
        Piece tail = set.pieces().get(1);
        assertEquals(89, train.cars());
        assertEquals(11, tail.cars());
        assertEquals(Doing.RUNS, train.doing());
        assertEquals(Doing.STALLS, tail.doing());
        assertEquals(1, set.trains());
        run(set, TrainSet.STALL_TICKS, 4);
        assertEquals(Doing.BURNS, tail.doing());
        assertEquals(0.0, set.drain(), 1.0E-12, "nothing comes off the bar until it has burned out");
        run(set, TrainSet.BURNOUT_TICKS, 4);
        assertEquals(1, set.pieces().size());
        assertEquals(0.11, set.drain(), 1.0E-9);
        assertEquals(0.0, set.drain(), 1.0E-12, "asked once");
        assertEquals(89, set.cars());
    }

    @Test
    void aCutInTheMiddleTurnsOutASecondTrain() {
        TrainSet set = whole(false, false);
        Piece train = set.pieces().get(0);
        set.cut(train, 49);
        Piece second = set.pieces().get(1);
        assertEquals(Doing.TURNS_OUT, second.doing());
        assertEquals(2, set.trains());
        run(set, TrainSet.TURN_OUT_TICKS, 4);
        assertTrue(second.runs());
        assertEquals(50, set.longest().cars());
        assertEquals(0.0, set.drain(), 1.0E-12);
    }

    @Test
    void aCutBehindTheHeadStallsTheHeadAndTheRestTurnsOut() {
        TrainSet set = whole(false, false);
        Piece head = set.pieces().get(0);
        set.cut(head, 4);
        assertEquals(Doing.STALLS, head.doing());
        assertEquals(5, head.cars());
        assertEquals(Doing.TURNS_OUT, set.pieces().get(1).doing());
        run(set, TrainSet.STALL_TICKS + TrainSet.BURNOUT_TICKS, 1);
        assertEquals(5 * TrainRules.BURNOUT_SHARE_SOLO, set.drain(), 1.0E-9, "alone, a car is worth a quarter more");
        assertEquals(1, set.trains());
    }

    @Test
    void dissonantPiecesCrawlBackUnlessFinished() {
        TrainSet set = whole(true, false);
        Piece train = set.pieces().get(0);
        set.cut(train, 88);
        Piece tail = set.pieces().get(1);
        run(set, TrainSet.STALL_TICKS, 4);
        assertEquals(Doing.CRAWLS, tail.doing());
        assertTrue(set.hitCrawler(tail, 0.01).isEmpty());
        assertEquals(Event.Kind.BURNING, set.hitCrawler(tail, 0.01).get(0).kind());
        run(set, TrainSet.BURNOUT_TICKS, 4);
        assertEquals(0.11, set.drain(), 1.0E-9);

        set.cut(train, 80);
        Piece again = set.pieces().get(1);
        run(set, TrainSet.STALL_TICKS + TrainSet.CRAWL_TICKS - 1, 4);
        assertEquals(Doing.CRAWLS, again.doing());
        List<Event> last = set.tick(4);
        assertEquals(Event.Kind.RECOUPLED, last.get(0).kind());
        assertEquals(0.0, set.drain(), 1.0E-12, "a piece that couples back on costs the bar nothing");
    }

    @Test
    void hollowRunsItsTailDeepAfterTwoBurnouts() {
        TrainSet set = whole(false, true);
        Piece train = set.pieces().get(0);
        set.cut(train, 94);
        run(set, TrainSet.STALL_TICKS + TrainSet.BURNOUT_TICKS, 4);
        assertFalse(set.deepTail());
        set.cut(train, 89);
        run(set, TrainSet.STALL_TICKS + TrainSet.BURNOUT_TICKS, 4);
        assertTrue(set.deepTail());
        assertEquals(90, train.cars());
        assertEquals(TrainSet.DEEP_UNDER, set.under(train, 89, false), 1.0E-12);
        assertEquals(0.0, set.under(train, 69, false), 1.0E-12);
        assertEquals(0.0, set.under(train, 89, true), 1.0E-12, "a hairpin or the Coil brings it up");
        set.phase();
        assertFalse(set.deepTail());
    }

    @Test
    void aCrawledPieceCouplesBackOnAndCanBeCutAgain() {
        TrainSet set = whole(false, false);
        set.recouples(true);
        Piece train = set.pieces().get(0);
        set.cut(train, 88);
        Piece tail = set.pieces().get(1);
        run(set, TrainSet.STALL_TICKS, 4);
        assertEquals(Doing.CRAWLS, tail.doing(), "re-coupling on: a stalled piece crawls for a tail");
        List<Event> done = List.of();
        for (int i = 0; i < TrainSet.CRAWL_TICKS && done.isEmpty(); i++) done = set.tick(4);
        assertEquals(Event.Kind.RECOUPLED, done.get(0).kind());
        assertEquals(89, set.cars());
        assertTrue(set.join(train, done.get(0).cars()));
        assertEquals(100, train.cars());
        assertEquals(0.0, set.drain(), 1.0E-12, "a piece that coupled back on takes nothing off the bar");
        assertFalse(set.join(tail, 3), "a piece that left the set takes no cars");
        assertFalse(set.cut(train, 88).isEmpty(), "the rejoined tail can be cut again");
        set.recouples(false);
        run(set, TrainSet.STALL_TICKS, 4);
        assertEquals(Doing.BURNS, set.pieces().get(1).doing(), "re-coupling off: it burns");
    }

    @Test
    void aSavedTrainComesBackInItsPieces() {
        TrainSet was = whole(false, false);
        Piece train = was.pieces().get(0);
        was.cut(train, 59);
        Piece second = was.pieces().get(1);
        TrainSet set = TrainSet.restored(false, false);
        for (Piece p : was.pieces()) {
            TrainPath path = new TrainPath(p.cars());
            path.lay(p.path().head(), 0.0, 0.0, 1.0);
            set.restore(path, p.doing(), p.ticks());
        }
        assertEquals(2, set.pieces().size());
        assertEquals(was.cars(), set.cars(), "no car is lost or made by a save");
        assertEquals(train.cars(), set.pieces().get(0).cars());
        assertEquals(second.doing(), set.pieces().get(1).doing(), "a piece comes back doing what it was doing");
        assertEquals(second.ticks(), set.pieces().get(1).ticks());
        assertEquals(0.0, set.drain(), 1.0E-12, "coming back takes nothing off the bar");
        assertFalse(set.cut(set.pieces().get(0), 30).isEmpty(), "a restored train can be cut");
    }
}

package io.github.stainlessstasis.manifold;

import io.github.stainlessstasis.manifold.factory.FactoryNetwork;
import io.github.stainlessstasis.manifold.factory.LineHandOff;
import io.github.stainlessstasis.manifold.factory.LineHandOff.Taken;
import io.github.stainlessstasis.manifold.rules.FactoryLine;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unloaded lines handed to a keeper and taken back on load (#2216, #1757), against a keeper that replays them as the
 * economy's database does: the line gives the measured clock's ingots within one step, is never run in two places,
 * and a link cut at either hand-over neither loses nor duplicates an item.
 */
class LineHandOffTest {
    private static final ResourceLocation IRON_INGOT = ResourceLocation.withDefaultNamespace("iron_ingot");

    /** A keeper like factory_hand / factory_take: holds lines by number, replays them to the time it is asked. */
    static final class FakeKeeper implements LineHandOff.Keeper {
        final Map<String, FactoryLine> lines = new HashMap<>();
        final Map<String, Long> seqs = new HashMap<>();
        long now;
        boolean reachable = true, loseAnswer, dropHand;
        int hands, takes;

        @Override
        public void hand(String lineId, long seq, GlobalPos at, FactoryLine line, Consumer<LineHandOff.Handed> done) {
            hands++;
            if (!reachable) {
                done.accept(LineHandOff.Handed.REFUSED);
                return;
            }
            if (dropHand) { // sent, and lost on the way
                done.accept(LineHandOff.Handed.UNKNOWN);
                return;
            }
            lines.put(lineId, line);
            seqs.put(lineId, seq);
            done.accept(loseAnswer ? LineHandOff.Handed.UNKNOWN : LineHandOff.Handed.HELD);
        }

        @Override
        public void take(String lineId, long seq, Consumer<Taken> done) {
            takes++;
            if (!reachable) {
                done.accept(Taken.UNREACHABLE);
                return;
            }
            FactoryLine line = lines.get(lineId);
            if (line == null || seqs.get(lineId) != seq) {
                done.accept(Taken.ABSENT);
                return;
            }
            line.advance(now);
            lines.remove(lineId);
            done.accept(new Taken(line, false));
        }
    }

    @BeforeAll
    static void fuels() {
        LineExportTest.fuels();
    }

    @AfterEach
    void noKeeper() {
        LineHandOff.setKeeper(null);
    }

    /** Runs the network, its hand-off looking every step, with every piece {@code near} or none. */
    private static void run(FactoryNetwork n, FakeKeeper k, long from, long to, boolean near) {
        for (long tick = from; tick <= to; tick++) {
            k.now = tick;
            n.tickEngine(tick, pos -> near);
            if (tick % FactoryLine.STEP_TICKS == 0) n.tickHandOff(tick, pos -> near);
        }
    }

    private static int measured(long end) {
        FactoryNetwork n = FactoryNetwork.create();
        LineExportTest.Built b = LineExportTest.build(n);
        LineExportTest.run(n, 1, end);
        return b.chest().countOf(IRON_INGOT);
    }

    @Test
    void anUnloadedLineRunsInTheKeeperAndComesBackOnLoad() {
        FakeKeeper k = new FakeKeeper();
        LineHandOff.setKeeper(k);
        FactoryNetwork n = FactoryNetwork.create();
        LineExportTest.Built b = LineExportTest.build(n);
        run(n, k, 1, 1000, true);
        assertEquals(0, k.hands, "a loaded line stays here");
        run(n, k, 1001, 3000, false);
        assertEquals(2, k.lines.size(), "both lines are the keeper's while nobody is near");
        int still = b.chest().countOf(IRON_INGOT);
        run(n, k, 3001, 3980, false);
        assertEquals(still, b.chest().countOf(IRON_INGOT), "a handed line is not also run here");
        run(n, k, 3981, 4000, true);
        assertTrue(k.lines.isEmpty(), "loading takes them back");
        int ingots = b.chest().countOf(IRON_INGOT), measured = measured(4000);
        System.out.printf("[handoff] ingots: handed %d, measured %d%n", ingots, measured);
        assertTrue(Math.abs(ingots - measured) <= 4, "within a step or two of the measured clock: " + ingots + " vs " + measured);
    }

    @Test
    void aLostAnswerAtHandOverIsSettledByATake() {
        FakeKeeper k = new FakeKeeper();
        k.loseAnswer = true;
        LineHandOff.setKeeper(k);
        FactoryNetwork n = FactoryNetwork.create();
        LineExportTest.Built b = LineExportTest.build(n);
        run(n, k, 1, 20, false); // handed; the answer is lost
        assertEquals(2, k.lines.size());
        int before = b.chest().countOf(IRON_INGOT);
        k.loseAnswer = false;
        run(n, k, 21, 60, false); // the take settles it: the keeper's line comes back, then it is handed again
        assertTrue(k.takes >= 2, "a take followed the lost answer");
        assertTrue(b.chest().countOf(IRON_INGOT) >= before, "nothing lost");
        assertEquals(2, k.lines.size(), "and it is the keeper's again, once, under a new number");
    }

    @Test
    void aHandTheKeeperNeverGotResumesHereAsItStood() {
        FakeKeeper k = new FakeKeeper();
        k.dropHand = true;
        LineHandOff.setKeeper(k);
        FactoryNetwork n = FactoryNetwork.create();
        LineExportTest.Built b = LineExportTest.build(n);
        run(n, k, 1, 500, true);
        int chest = b.chest().countOf(IRON_INGOT);
        run(n, k, 501, 520, false); // handed, never got there
        run(n, k, 521, 540, true);  // the take finds nothing: the line goes on as it stood
        assertTrue(k.lines.isEmpty(), "nothing runs in the keeper");
        assertTrue(n.lineIds().stream().noneMatch(n.getHandOff()::isHeld), "nor is anything held for it");
        run(n, k, 541, 1000, true);
        assertTrue(b.chest().countOf(IRON_INGOT) > chest, "it runs here again");
    }

    @Test
    void aKeeperThatCannotBeReachedLeavesLinesOnTheMeasuredClock() {
        FakeKeeper k = new FakeKeeper();
        k.reachable = false;
        LineHandOff.setKeeper(k);
        FactoryNetwork n = FactoryNetwork.create();
        LineExportTest.Built b = LineExportTest.build(n);
        run(n, k, 1, 2000, false);
        assertTrue(n.lineIds().stream().noneMatch(n::isSuspended), "refused lines run here");
        assertTrue(k.hands <= 2 * (1 + 2000 / 1200), "and are offered again only now and then: " + k.hands);
        assertTrue(Math.abs(b.chest().countOf(IRON_INGOT) - measured(2000)) <= 2, "at the measured clock's pace");
    }

    @Test
    void anUnreachableKeeperAtTakeLeavesTheLineSuspendedUntilItAnswers() {
        FakeKeeper k = new FakeKeeper();
        LineHandOff.setKeeper(k);
        FactoryNetwork n = FactoryNetwork.create();
        LineExportTest.Built b = LineExportTest.build(n);
        run(n, k, 1, 1000, false);
        k.reachable = false;
        run(n, k, 1001, 1200, true);
        int waiting = b.chest().countOf(IRON_INGOT);
        run(n, k, 1201, 1400, true);
        assertEquals(waiting, b.chest().countOf(IRON_INGOT), "neither here nor lost while the keeper can't answer");
        assertEquals(2, k.lines.size());
        k.reachable = true;
        run(n, k, 1401, 1420, true);
        assertTrue(k.lines.isEmpty());
        assertTrue(b.chest().countOf(IRON_INGOT) > waiting, "the keeper's run comes back");
    }
}

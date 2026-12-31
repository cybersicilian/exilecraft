package com.cybersicilian.exile.rules.sim;

import com.cybersicilian.exile.rules.realm.RealmFixture;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.world.PlayerOrder;
import com.cybersicilian.exile.rules.sim.FakeLedger.Fault;
import com.cybersicilian.exile.rules.sim.SimClient.Save;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.*;

/** The link's promises (#1755): nothing reported is lost, nothing counts twice, and a save puts the ledger where it was. */
class SimClientTest {
    private static final PlayerOrder ORDER = new PlayerOrder(new HouseId(1), PlayerOrder.Kind.HOLD_PEACE, 0);

    private final FakeLedger ledger = new FakeLedger();
    private final AtomicBoolean cut = new AtomicBoolean();
    private final List<String> log = new ArrayList<>();
    private final List<SimClient> clients = new ArrayList<>();
    /** What the game heard. */
    private final List<Integer> opened = new ArrayList<>();
    private final List<Integer> seasons = new ArrayList<>();

    @AfterEach
    void close() {
        clients.forEach(SimClient::close);
    }

    private SimClient client(Save save) {
        SimClient c = new SimClient(token -> {
            if (cut.get()) throw new IOException("no server");
            return ledger;
        }, save, s -> {
            synchronized (log) {
                log.add(s);
            }
        }, 5);
        clients.add(c);
        return c;
    }

    private void until(SimClient c, BooleanSupplier done) {
        long end = System.nanoTime() + 20_000_000_000L;
        while (!done.getAsBoolean()) {
            if (System.nanoTime() > end) fail("never came: " + c.status() + " " + c.save() + " " + log);
            c.poll(new SimService.Listener() {
                @Override
                public void opened(SimService.Opened o) {
                    opened.add(o.state().turn());
                }

                @Override
                public void season(SimService.Season s) {
                    assertEquals(s.turn(), s.after().turn());
                    seasons.add(s.turn());
                }
            });
            Thread.onSpinWait();
        }
    }

    private SimClient made() {
        SimClient c = client(Save.NEW);
        RealmFixture.Setup f = RealmFixture.setup(1, 12);
        c.make(new SimService.Spec(f.config(), f.lands(), List.of(), 3, 4, Optional.of(new SimService.Starfall(2, 400))));
        until(c, () -> !opened.isEmpty());
        assertEquals(List.of(4), opened);
        return c;
    }

    @Test
    void aQueuedSeasonIsNotYetAnAcknowledgedSeason() {
        SimClient c = made();
        until(c, () -> c.status().state() == SimService.State.LIVE);
        c.turn(Optional.empty());
        assertEquals(5, c.turn());
        assertEquals(4, c.status().turn());
        until(c, () -> seasons.contains(5));
        assertEquals(5, c.status().turn());
    }

    private void turn(SimClient c) {
        c.turn(Optional.empty());
        int t = c.turn();
        until(c, () -> seasons.contains(t));
    }

    @Test
    void nothingHappensUntilAWorldIsAskedFor() throws InterruptedException {
        SimClient c = client(Save.NEW);
        c.deed("early", ORDER);
        c.turn(Optional.empty());
        Thread.sleep(50);
        assertEquals(Save.NEW, c.save());
        assertEquals(SimService.State.NONE, c.status().state());
        assertEquals(0, ledger.worlds);
    }

    @Test
    void aHistoryThatNeverMovesIsGivenUpNotWaitedOnForever() {
        ledger.stuckAt = 2;   // a module that fails the same season every time
        SimClient c = client(Save.NEW);
        RealmFixture.Setup f = RealmFixture.setup(1, 12);
        c.make(new SimService.Spec(f.config(), f.lands(), List.of(), 3, 4, Optional.empty()));
        until(c, () -> c.status().state() == SimService.State.REFUSED);
        assertTrue(c.status().why().contains("season 2 of 4"), c.status().why());
        assertTrue(opened.isEmpty());
    }

    @Test
    void aDatabaseThatDoesNotServeTheGamesContractStandsTheRealmDown() {
        ledger.speak = new SimWire.Answer("the game speaks contract 2; this database serves up to 1: update the database");
        SimClient c = client(Save.NEW);
        RealmFixture.Setup f = RealmFixture.setup(1, 12);
        c.make(new SimService.Spec(f.config(), f.lands(), List.of(), 3, 4, Optional.empty()));
        until(c, () -> c.status().state() == SimService.State.REFUSED);
        assertTrue(c.status().why().contains("update the database"), c.status().why());
        assertEquals(0, ledger.worlds, "nothing is asked of a database that refused the contract");
        assertEquals(List.of(SimContract.SPOKEN), ledger.spoken);
    }

    @Test
    void aDatabaseWithoutSpeakIsContractOneAndServed() {
        ledger.speak = new SimWire.Answer("No such reducer", true);
        SimClient c = made();
        until(c, () -> c.status().state() == SimService.State.LIVE);
        assertEquals(List.of(SimContract.SPOKEN), ledger.spoken, "said once, when the wire opened");
    }

    @Test
    void theWorldsIdentityIsMadeForWhoeverAsksBeforeAnyHistory() {
        SimClient c = client(Save.NEW);
        assertEquals("secret", c.identity(20_000), "the economy's link asks before the realm makes a world (#2320)");
        assertEquals(new Save("secret", -1, List.of()), c.save(), "kept in the save, for every system of the world");
        assertEquals(0, ledger.worlds);
    }

    @Test
    void anIdentityOutOfReachIsBlank() {
        cut.set(true);
        assertEquals("", client(Save.NEW).identity(50));
    }

    @Test
    void aWorldIsMadeAndItsSeasonsTurn() {
        SimClient c = made();
        assertEquals("secret", c.save().token());
        c.deed("a", ORDER);
        turn(c);
        turn(c);
        assertEquals(List.of(5, 6), seasons);
        assertEquals(6, c.records().orElseThrow().turn());
        assertEquals(new Save("secret", 6, List.of()), c.save());
        assertEquals(List.of("a"), ledger.deedsOf.get(5));
        assertEquals(List.of(), ledger.deedsOf.get(6));
        assertEquals(SimService.State.LIVE, c.status().state());
    }

    @Test
    void aSeasonOnTheEconomySendsOnlyItsNameTheLandsAndWhoIsNear() {
        SimClient c = made();
        c.turn(new SimService.EconomyReport("Coral", Map.of("b-town", 22, "a-town", 7), Set.of("b-town")));
        until(c, () -> seasons.contains(5));
        assertEquals("{\"economy\":\"Coral\",\"lands\":{\"a-town\":7,\"b-town\":22},\"near\":[\"b-town\"]}",
                ledger.reportOf.get(5));
        turn(c);
        assertEquals("", ledger.reportOf.get(6), "a plain season still sends no report");
    }

    @Test
    void aLostAnswerCountsOnce() {
        SimClient c = made();
        ledger.faults.put("do_deed", Fault.DEAF);
        ledger.faults.put("turn", Fault.DEAF);
        c.deed("a", ORDER);
        c.turn(Optional.empty());
        until(c, () -> c.status().state() == SimService.State.UNREACHABLE);
        synchronized (ledger) {
            ledger.faults.clear();
        }
        until(c, () -> seasons.contains(5));
        assertEquals(5, ledger.turn);
        assertEquals(List.of("a"), ledger.deedsOf.get(5));
    }

    @Test
    void outOfReachReportsWaitInOrder() {
        SimClient c = made();
        ledger.faults.put("do_deed", Fault.LOST);
        c.deed("a", ORDER);
        c.turn(Optional.empty());
        c.deed("b", ORDER);
        c.turn(Optional.empty());
        until(c, () -> c.status().state() == SimService.State.UNREACHABLE);
        assertEquals(4, c.save().outbox().size());
        assertEquals(6, c.turn());
        synchronized (ledger) {
            ledger.faults.clear();
        }
        until(c, () -> seasons.contains(6));
        assertEquals(List.of(5, 6), seasons);
        assertEquals(List.of("a"), ledger.deedsOf.get(5));
        assertEquals(List.of("b"), ledger.deedsOf.get(6));
    }

    @Test
    void aSaveOpenedWithTheServerDownSendsItsOutboxLater() {
        SimClient c = made();
        Save save = c.save();
        c.close();
        cut.set(true);
        opened.clear();
        SimClient d = client(save);
        d.deed("a", ORDER);
        d.turn(Optional.empty());
        until(d, () -> d.status().state() == SimService.State.UNREACHABLE);
        assertEquals(2, d.save().outbox().size());
        cut.set(false);
        until(d, () -> seasons.contains(5));
        assertEquals(List.of(4), opened);
        assertEquals(List.of("a"), ledger.deedsOf.get(5));
    }

    /** The server stops between the season turning and the game taking it in. */
    @Test
    void aSeasonNotYetTakenInTurnsAgainFromTheSave() {
        SimClient c = made();
        c.deed("a", ORDER);
        c.turn(Optional.empty());
        long end = System.nanoTime() + 20_000_000_000L;
        while (true) {
            synchronized (ledger) {
                if (ledger.turn == 5) break;
            }
            assertTrue(System.nanoTime() < end);
            Thread.onSpinWait();
        }
        Save save = c.save();
        assertEquals(4, save.taken());
        c.close();
        SimClient d = client(save);
        until(d, () -> seasons.contains(5));
        assertEquals(List.of(5), seasons);
        assertEquals(List.of("a"), ledger.deedsOf.get(5));
        assertEquals(List.of(), d.save().outbox());
    }

    @Test
    void anOlderSavePutsTheLedgerBack() {
        SimClient c = made();
        turn(c);
        Save save = c.save();
        c.deed("a", ORDER);
        turn(c);
        turn(c);
        c.deed("b", ORDER);
        c.close();
        opened.clear();
        seasons.clear();
        SimClient d = client(save);
        until(d, () -> !opened.isEmpty());
        assertEquals(List.of(5), opened);
        assertEquals(5, ledger.turn);
        d.deed("a", ORDER);
        turn(d);
        assertEquals(List.of("a"), ledger.deedsOf.get(6));
    }

    @Test
    void aSaveOlderThanTheLedgerKeepsIsRefusedAndStays() {
        SimClient c = made();
        Save save = c.save();
        turn(c);
        c.close();
        ledger.oldest = 5;
        SimClient d = client(save);
        until(d, () -> d.status().state() == SimService.State.REFUSED);
        assertEquals("not that turn", d.status().why());
        d.turn(Optional.empty());
        assertEquals(5, ledger.turn);
        assertEquals(1, d.save().outbox().size());
    }

    @Test
    void aRefusedDeedIsDroppedAndTheNextGoOn() {
        SimClient c = made();
        c.deed("bad", ORDER);
        c.deed("a", ORDER);
        turn(c);
        assertEquals(List.of("a"), ledger.deedsOf.get(5));
        assertTrue(log.stream().anyMatch(s -> s.contains("bad")), log.toString());
    }

    @Test
    void aClockedWorldsSeasonsComeBackOnTheirOwnAndASaveGoesOnNotBack() {
        SimClient c = made();
        SimService.Calendar calendar = new SimService.Calendar(12, 14, 61, 240, 0);
        SimService.EconomyReport r = new SimService.EconomyReport("Coral", Map.of("a-town", 7), Set.of());
        assertFalse(c.clock(r, calendar), "the game turns its seasons until the database has the clock");
        until(c, c::clocked);
        assertTrue(c.clock(r, calendar));
        assertTrue(ledger.clockReport.contains("\"economy\":\"Coral\""), ledger.clockReport);
        ledger.season();
        ledger.season();
        until(c, () -> seasons.size() == 2);
        assertEquals(List.of(5, 6), seasons, "the database's own seasons come back in order");
        c.deed("d1", ORDER);
        until(c, () -> ledger.deeds.containsKey("d1") && c.save().outbox().isEmpty());
        Save save = c.save();
        assertEquals(6, save.taken());
        c.close();
        ledger.season();
        ledger.season();   // the world went on while the server was off
        SimClient again = client(save);
        until(again, () -> seasons.size() == 4);
        assertEquals(List.of(5, 6, 7, 8), seasons);
        assertEquals(List.of(4, 6), opened, "the save opened where it was, and went on");
        assertEquals(8, ledger.turn, "never back");
    }
}

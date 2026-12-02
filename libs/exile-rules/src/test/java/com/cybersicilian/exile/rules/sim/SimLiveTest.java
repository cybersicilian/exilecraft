package com.cybersicilian.exile.rules.sim;

import com.cybersicilian.exile.rules.realm.FeaturedFixture;
import com.cybersicilian.exile.rules.realm.RealmFixture;
import com.cybersicilian.exile.rules.realm.WorldTurn;
import com.cybersicilian.exile.rules.realm.history.History;
import com.cybersicilian.exile.rules.realm.history.Shocks;
import com.cybersicilian.exile.rules.realm.model.RealmState;
import com.cybersicilian.exile.rules.realm.world.PlayerOrder;
import com.cybersicilian.exile.rules.realm.world.WorldView;
import com.cybersicilian.exile.rules.sim.SimClient.Save;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The link against a running module, which must do as the Java rules do. Opt-in, through
 * {@code libs/exile-sim/module/local.sh ../../../gradlew :exile-rules:test --tests '*SimLiveTest'}.
 */
@EnabledIfEnvironmentVariable(named = "EXILE_SIM_URL", matches = ".+")
class SimLiveTest {
    private static final int YEARS = 30;
    private static final int TURNS = YEARS * 4;

    private final List<RealmState> opened = new ArrayList<>();
    private final List<SimService.Season> seasons = new ArrayList<>();
    private final AtomicBoolean cut = new AtomicBoolean();
    private WorldView towns;

    private static SimWire wire(String token) throws IOException {
        return new SpacetimeLink(System.getenv("EXILE_SIM_URL"), System.getenv("EXILE_SIM_DB"), token);
    }

    /** A link whose answers are lost while it is cut, though what it carried arrived. */
    private SimWire flaky(String token) throws IOException {
        SimWire w = wire(token);
        return new SimWire() {
            @Override
            public Answer call(String reducer, List<Object> args) throws IOException {
                Answer a = w.call(reducer, args);
                if (cut.get()) throw new IOException("cut");
                return a;
            }

            @Override
            public List<Map<String, Object>> rows(String view) throws IOException {
                return w.rows(view);
            }

            @Override
            public String token() {
                return w.token();
            }

            @Override
            public void close() {
                w.close();
            }
        };
    }

    private void until(SimClient c, BooleanSupplier done) throws InterruptedException {
        for (long end = System.nanoTime() + TimeUnit.MINUTES.toNanos(2); !done.getAsBoolean(); Thread.sleep(5)) {
            assertTrue(System.nanoTime() < end, () -> "never came: " + c.status());
            c.poll(new SimService.Listener() {
                @Override
                public void opened(SimService.Opened o) {
                    opened.add(o.state());
                    towns = o.towns();
                }

                @Override
                public void season(SimService.Season s) {
                    seasons.add(s);
                }
            });
        }
    }

    private static SimService.Spec spec(RealmFixture.Setup f, Optional<SimService.Starfall> starfall) {
        return new SimService.Spec(f.config(), f.lands(), FeaturedFixture.quotas(RealmFixture.points(11, 40)), 3, TURNS, starfall);
    }

    @Test
    void aStarfallStrikesInItsTurn() throws Exception {
        RealmFixture.Setup f = FeaturedFixture.setup(11, 40);
        History.Outcome before = History.run(f.genesis(), f.world(), f.config(), YEARS / 2, (r, w) -> { });
        History.Outcome java = History.run(before.state(),
                before.world().withShocks(List.of(Shocks.starfall(f.lands(), 400))), f.config(), YEARS / 2, (r, w) -> { });
        try (SimClient c = new SimClient(SimLiveTest::wire, Save.NEW, System.out::println, 50)) {
            c.make(spec(f, Optional.of(new SimService.Starfall(TURNS / 2, 400))));
            until(c, () -> !opened.isEmpty());
            assertEquals(java.state(), opened.get(0));
        }
    }

    @Test
    void theModuleDoesAsTheJavaDoesAndLosesNothing() throws Exception {
        RealmFixture.Setup f = FeaturedFixture.setup(11, 40);
        History.Outcome java = History.run(f.genesis(), f.world(), f.config(), YEARS, (r, w) -> { });
        Save save;
        RealmState base;
        Save older;
        try (SimClient c = new SimClient(this::flaky, Save.NEW, System.out::println, 50)) {
            c.make(spec(f, Optional.empty()));
            until(c, () -> !opened.isEmpty());
            assertEquals(java.state(), opened.get(0), "the history is the Java's");
            assertFalse(opened.get(0).sites().isEmpty(), "with its sites");
            assertEquals(java.world().towns(), towns.towns());
            older = c.save();

            // A season on reported towns, with an order, and the link cut as both are sent.
            PlayerOrder order = new PlayerOrder(java.state().houses().get(0).id(), PlayerOrder.Kind.HOLD_PEACE, 0);
            cut.set(true);
            c.deed("d1", order);
            c.turn(Optional.of(new SimService.Report(java.world().towns(), java.world().ties(), List.of())));
            until(c, () -> c.status().state() == SimService.State.UNREACHABLE);
            cut.set(false);
            until(c, () -> seasons.size() == 1);
            WorldView w = new WorldView(f.lands(), java.world().towns(), java.world().ties(), List.of(), List.of(), List.of(order));
            assertEquals(WorldTurn.run(java.state(), w, f.config()).next(), seasons.get(0).after(), "the season is the Java's");
            assertEquals(SimService.State.LIVE, c.status().state());

            c.turn(Optional.empty());
            until(c, () -> seasons.size() == 2);
            assertEquals(TURNS + 2, c.records().orElseThrow().turn());
            List<SimService.Past> past = c.look(1, TURNS + 2).get(1, TimeUnit.MINUTES);
            assertEquals(TURNS + 2, past.size());
            assertEquals(seasons.get(0).events(), past.get(TURNS).events());
            base = c.records().orElseThrow();
            save = c.save();
            assertEquals(List.of(), save.outbox());
        }
        // The world is opened again where it was, then from an older save.
        opened.clear();
        try (SimClient c = new SimClient(SimLiveTest::wire, save, System.out::println, 50)) {
            until(c, () -> !opened.isEmpty());
            assertEquals(base, opened.get(0));
        }
        opened.clear();
        try (SimClient c = new SimClient(SimLiveTest::wire, older, System.out::println, 50)) {
            until(c, () -> !opened.isEmpty());
            assertEquals(java.state(), opened.get(0), "the ledger went back");
        }
        // Someone else.
        try (SimWire b = wire("")) {
            for (String view : List.of("my_worlds", "my_ledgers", "my_seasons")) assertEquals(List.of(), b.rows(view));
            assertEquals("no such world", b.call("turn", List.of(1, TURNS + 1, "")).refusal());
        }
    }
}

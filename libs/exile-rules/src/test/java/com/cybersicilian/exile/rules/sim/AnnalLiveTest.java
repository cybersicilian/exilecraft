package com.cybersicilian.exile.rules.sim;

import com.cybersicilian.exile.rules.realm.FeaturedFixture;
import com.cybersicilian.exile.rules.realm.RealmFixture;
import com.cybersicilian.exile.rules.realm.calc.Geo;
import com.cybersicilian.exile.rules.realm.calc.Index;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.step.CouncilOptions;
import com.cybersicilian.exile.rules.realm.step.CouncilResults;
import com.cybersicilian.exile.rules.realm.world.CompanyView;
import com.cybersicilian.exile.rules.realm.world.PlayerOrder;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

/** Exercise the same client and season decoder as Legends, with no database or account. */
@EnabledIfSystemProperty(named = "exile.annal", matches = ".+")
class AnnalLiveTest {
    @Test
    void realSeasonsReopen(@TempDir Path save) throws Exception {
        var binary = Path.of(System.getProperty("exile.annal"));
        for (long seed : new long[]{27, 11, 2027}) {
            var folder = save.resolve(Long.toString(seed));
            var f = FeaturedFixture.setup(seed, 40);
            var spec = new SimService.Spec(f.config(), f.lands(), FeaturedFixture.quotas(RealmFixture.points(seed, 40)),
                    3, 120, Optional.of(new SimService.Starfall(60, 400)));
            var saved = SimClient.Save.NEW;
            for (int start = 0; start < 2; start++) {
                try (var wire = new AnnalWire(binary, folder);
                     var c = new SimClient(token -> wire, saved, System.err::println, 10, () -> "")) {
                    if (start == 0) c.make(spec);
                    await(c, 120 + start);
                    var pages = c.look(1, 120).get(60, TimeUnit.SECONDS);
                    assertEquals(120, pages.size());
                    assertTrue(pages.stream().anyMatch(p -> !p.events().isEmpty()));
                    assertFalse(c.records().orElseThrow().sites().isEmpty());
                    c.turn(Optional.empty());
                    await(c, 121 + start);
                    saved = c.save();
                    assertEquals(AnnalWire.ID, saved.token());
                }
            }
        }
    }

    @Test
    void theCouncilsOrderReachesTheSeasonBeforeTheFirstMarketSync(@TempDir Path save) throws Exception {
        var binary = Path.of(System.getProperty("exile.annal"));
        var folder = save.resolve("council");
        var f = FeaturedFixture.setup(27, 40);
        var spec = new SimService.Spec(f.config(), f.lands(), FeaturedFixture.quotas(RealmFixture.points(27, 40)),
                3, 12, Optional.empty());
        var geo = Geo.of(f.lands());
        SimClient.Save saved;
        PlayerOrder order;
        try (var wire = new AnnalWire(binary, folder);
             var c = new SimClient(token -> wire, SimClient.Save.NEW, System.err::println, 10, () -> "")) {
            c.make(spec);
            await(c, 12);
            assertTrue(wire.standaloneCompanies());
            var start = new Index(c.records().orElseThrow(), f.world(), geo, f.config());
            var home = f.lands().stream().map(l -> l.id()).filter(l -> start.barony(l).isEmpty())
                    .filter(l -> start.tops().stream().anyMatch(t -> geo.hops(l, start.seat(t)) <= f.config().tuning().reachHops()))
                    .findFirst().orElseThrow();
            var member = new CompanyView.Member("one", Person.Sex.FEMALE, true);
            var company = new CompanyView("c:one", Optional.of(home), List.of(member));
            var report = new SimService.EconomyReport("world", Map.of(), Set.of(), List.of(company));
            c.turn(report);
            await(c, 13);
            var state = c.records().orElseThrow();
            var house = state.companies().getFirst().house();
            var leader = state.seats().getFirst().person();
            var ix = new Index(state, f.world(), geo, f.config());
            assertEquals(Optional.of(leader), ix.barony(home).orElseThrow().holder());
            var options = new CouncilOptions(ix, house, Optional.of(home), Optional.of(leader));
            var target = ix.tops().stream().filter(options::canForge).findFirst().orElseThrow();
            order = new PlayerOrder(house, PlayerOrder.Kind.FABRICATE, target.id().v());
            c.deed("petition", order);
            c.turn(report);
            await(c, 14);
            var past = c.look(14, 14).get(60, TimeUnit.SECONDS).getFirst();
            assertTrue(new CouncilResults(c.records().orElseThrow(), past.events()).recorded(order));
            saved = c.save();
            assertTrue(saved.outbox().isEmpty());
        }
        try (var wire = new AnnalWire(binary, folder);
             var c = new SimClient(token -> wire, saved, System.err::println, 10, () -> "")) {
            await(c, 14);
            var past = c.look(14, 14).get(60, TimeUnit.SECONDS).getFirst();
            var state = c.records().orElseThrow();
            assertTrue(new CouncilResults(state, past.events()).recorded(order));
            assertEquals(1, state.claims().stream().filter(cl -> cl.house().equals(order.house())
                    && cl.on().v() == order.target()).count());
        }
    }

    private static void await(SimClient c, int turn) throws InterruptedException {
        long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(90);
        while (c.records().isEmpty() || c.status().state() != SimService.State.LIVE || c.save().taken() != turn) {
            assertNotEquals(SimService.State.REFUSED, c.status().state(), c.status().why());
            assertTrue(System.nanoTime() < end, () -> c.status().toString());
            c.poll(new SimService.Listener() {
                public void opened(SimService.Opened o) {}
                public void season(SimService.Season s) { assertEquals(s.turn(), s.after().turn()); }
            });
            Thread.sleep(10);
        }
    }
}

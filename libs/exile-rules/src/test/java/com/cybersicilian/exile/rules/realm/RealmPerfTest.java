package com.cybersicilian.exile.rules.realm;

import com.cybersicilian.exile.rules.realm.calc.Geo;
import com.cybersicilian.exile.rules.realm.history.History;
import com.cybersicilian.exile.rules.realm.model.RealmState;
import com.cybersicilian.exile.rules.realm.world.WorldView;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The budget: 300 years (1,200 turns) over ~40 regions in a few seconds, and a live season for ~12 realms well under
 * 50 ms. Measured in this thread's CPU time, so a busy shared machine does not fail it.
 */
@Tag("perf")
class RealmPerfTest {
    private static final ThreadMXBean CPU = ManagementFactory.getThreadMXBean();

    @Test
    void threeHundredYearsInAFewSeconds() {
        RealmFixture.Setup f = RealmFixture.setup(11, 40);
        History.run(f.genesis(), f.world(), f.config(), 20, (r, w) -> { });
        long start = CPU.getCurrentThreadCpuTime();
        History.run(f.genesis(), f.world(), f.config(), 300, (r, w) -> { });
        long ms = (CPU.getCurrentThreadCpuTime() - start) / 1_000_000;
        System.out.println("300 years over 40 regions: " + ms + " ms CPU");
        assertTrue(ms <= 5_000, "300 years took " + ms + " ms CPU");
    }

    @Test
    void aLiveSeasonIsWellUnderBudget() {
        RealmFixture.Setup f = RealmFixture.setup(12, 60);
        History.Outcome o = History.run(f.genesis(), f.world(), f.config(), 120, (r, w) -> { });
        RealmState s = o.state();
        WorldView w = o.world();
        long realms = s.holdings().stream().filter(h -> h.liege().isEmpty()).count();
        Geo geo = Geo.of(w.lands());
        for (int i = 0; i < 50; i++) WorldTurn.run(s, w, f.config(), geo);
        int n = 200;
        long start = CPU.getCurrentThreadCpuTime();
        for (int i = 0; i < n; i++) WorldTurn.run(s, w, f.config());
        double ms = (CPU.getCurrentThreadCpuTime() - start) / 1e6 / n;
        System.out.printf("a live season: %.2f ms CPU (%d realms, %d holdings, %d people)%n", ms, realms,
                s.holdings().size(), s.people().size());
        assertTrue(ms < 50, "a season took " + ms + " ms");
    }
}

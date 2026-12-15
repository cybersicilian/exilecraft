package com.cybersicilian.exile.rules.sim;

import com.cybersicilian.exile.rules.realm.FeaturedFixture;
import com.cybersicilian.exile.rules.realm.RealmFixture;
import java.nio.file.Path;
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

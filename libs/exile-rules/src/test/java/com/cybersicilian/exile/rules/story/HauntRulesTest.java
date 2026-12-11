package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.realm.FeaturedFixture;
import com.cybersicilian.exile.rules.realm.RealmFixture;
import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.history.History;
import com.cybersicilian.exile.rules.story.delve.Delve;
import com.cybersicilian.exile.rules.story.delve.DelveLayout;
import com.cybersicilian.exile.rules.story.delve.Delves;
import com.cybersicilian.exile.rules.story.delve.HauntRules;
import com.cybersicilian.exile.rules.story.delve.Layouts;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Pure unit tests for {@link HauntRules} (#3240): deterministic (site, depth) re-lay, soft cap, omens, and plot slots. */
class HauntRulesTest {
    @Test
    void seedAndRelayAreDeterministicPerSiteAndDepth() {
        RealmFixture.Setup f = FeaturedFixture.setup(7L, 30);
        List<RealmEvent> all = new ArrayList<>();
        History.Outcome end = History.run(f.genesis(), f.world(), f.config(), 200, (r, x) -> all.addAll(r.events()));
        StoryWorld w = new StoryWorld(end.state(), end.world(), f.config(), all);
        List<Delve> delves = Delves.plan(w, Director.Config.defaults());
        assertTrue(!delves.isEmpty(), "seeded history produces at least one delve");
        Delve delve = delves.get(0);
        int site = delve.site().id().v();

        long s1a = HauntRules.seed(42L, site, 1);
        long s1b = HauntRules.seed(42L, site, 1);
        long s2 = HauntRules.seed(42L, site, 2);
        assertEquals(s1a, s1b);
        assertNotEquals(s1a, s2);

        DelveLayout d1a = Layouts.lay(delve, s1a);
        DelveLayout d1b = Layouts.lay(delve, s1b);
        DelveLayout d2 = Layouts.lay(delve, s2);
        assertEquals(d1a, d1b, "same (site, depth) lays identical rooms and corridors");
        assertEquals(d1a.rooms().size(), d2.rooms().size(), "depth+1 keeps the same delve plan room count");
    }

    @Test
    void bandRisesEveryTwoDepthsAndRespectsSoftCapUntilPostGame() {
        assertEquals(2, HauntRules.band(2, 0, 3, false));
        assertEquals(2, HauntRules.band(2, 1, 3, false));
        assertEquals(3, HauntRules.band(2, 2, 3, false));
        assertEquals(4, HauntRules.band(2, 4, 3, false));   // capped at groupAct + 1 = 4
        assertEquals(4, HauntRules.band(2, 12, 3, false));  // soft cap holds at groupAct + 1
        assertEquals(10, HauntRules.band(2, 20, 10, false));
        assertEquals(12, HauntRules.band(2, 20, 10, true)); // post-game lifts cap
    }

    @Test
    void omensWidenHoardSkipDepthAndScaleHealth() {
        assertEquals(1, HauntRules.hoardRolls(1, List.of()));
        assertEquals(3, HauntRules.hoardRolls(1, List.of("exile_legends:lords", "exile_legends:mist")));
        assertEquals(4, HauntRules.hoardRolls(1, List.of("lords", "mist", "flood", "ash"))); // clamped at 3
        assertEquals(6, HauntRules.hoardRolls(1, List.of("lords", "pact")));                  // (1 + 2) * 2
        assertEquals(3, HauntRules.effectiveDepth(3, List.of("mist")));
        assertEquals(4, HauntRules.effectiveDepth(3, List.of("exile_legends:depth")));
        assertTrue(HauntRules.healthScale(4, 2) > HauntRules.healthScale(4, 0));
        assertEquals(256, HauntRules.hauntPlot(40, 0));
        assertEquals(305, HauntRules.hauntPlot(300, 5));
    }
}

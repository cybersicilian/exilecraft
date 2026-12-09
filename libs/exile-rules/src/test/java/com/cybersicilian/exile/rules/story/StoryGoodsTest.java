package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.realm.model.Artifact;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import com.cybersicilian.exile.rules.story.delve.Delve;
import com.cybersicilian.exile.rules.story.delve.Delve.Content;
import com.cybersicilian.exile.rules.story.delve.Delves;
import com.cybersicilian.exile.rules.story.delve.Goods;
import com.cybersicilian.exile.rules.story.delve.Goods.Good;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Grave goods and hoards from the history, never a random table (#2329): over featured histories, every grave and
 * every lost heirloom of a delve yields its good, each traced to one content and so to one event, graded within the
 * delve's band, and the same ledger gives the same goods.
 */
class StoryGoodsTest {
    private static final long[] SEEDS = {1, 2, 3};

    @Test
    void everyGraveAndHoardYieldsGoodsFromItsOwnHistory() {
        Director.Config cfg = Director.Config.defaults();
        Map<String, Integer> kinds = new TreeMap<>();
        int titled = 0;
        for (long seed : SEEDS) {
            StoryWorld w = StorySitesTest.world(seed);
            Set<PersonId> holders = Goods.titled(w);
            for (Delve d : Delves.plan(w, cfg)) {
                List<Good> goods = Goods.of(d, w, holders);
                assertEquals(goods, Goods.of(d, w, holders), "one delve, one list: " + d.site());
                List<Content> contents = d.contents();
                for (Good g : goods) {
                    assertTrue(contents.contains(g.source()), "rests on a content of the delve: " + g);
                    assertTrue(w.event(g.event()).isPresent(), "cites a told event: " + g);
                    assertTrue(g.grade() >= Goods.lowest(d.band()) && g.grade() <= Goods.highest(d.band()),
                            "graded within acts " + d.band() + ": " + g);
                    assertEquals(g.kind() == Goods.Kind.HEIRLOOM, g.heirloom().isPresent(), g.toString());
                    kinds.merge(g.kind().name(), 1, Integer::sum);
                    if (g.titled()) titled++;
                }
                for (Content c : contents) {
                    long of = goods.stream().filter(g -> g.source().equals(c)).count();
                    switch (c) {
                        case Content.Lost l -> {
                            List<Good> h = goods.stream().filter(g -> g.source().equals(l)
                                    && g.kind() == Goods.Kind.HEIRLOOM).toList();
                            assertEquals(1, h.size(), "one heirloom for " + l);
                            Artifact a = w.artifact(l.artifact().id()).orElseThrow();
                            Goods.Heirloom x = h.get(0).heirloom().orElseThrow();
                            assertEquals(l.artifact(), x.artifact());
                            assertEquals(a.form(), x.form());
                            assertEquals(a.materialTag(), x.material());
                        }
                        case Content.Grave g -> assertEquals(1, of, "one good for the grave " + g);
                        default -> assertEquals(0, of, "no goods from " + c);
                    }
                }
            }
        }
        System.out.println("Goods over seeds 1-3 by kind: " + kinds + "; of title-holders " + titled);
        for (Goods.Kind k : List.of(Goods.Kind.GEAR, Goods.Kind.KEEPSAKE, Goods.Kind.HEIRLOOM)) {
            assertTrue(kinds.containsKey(k.name()), "a " + k + ": " + kinds);
        }
    }
}

package com.cybersicilian.exile.rules.order;

import com.cybersicilian.exile.rules.realm.RealmFixture;
import com.cybersicilian.exile.rules.realm.calc.Geo;
import com.cybersicilian.exile.rules.realm.history.History;
import com.cybersicilian.exile.rules.realm.world.TownRank;
import com.cybersicilian.exile.rules.realm.world.TownView;
import com.cybersicilian.exile.rules.realm.world.WorldView;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * #2119: a new world has Vigil cells in its towns, and a letter's rumour chain leads from any town to a member, each
 * link nearer.
 */
class VigilCellsTest {
    private static WorldView world(long seed) {
        RealmFixture.Setup f = RealmFixture.setup(seed, 40);
        return History.run(f.genesis(), f.world(), f.config(), 300, (r, x) -> { }).world();
    }

    @Test
    void aWorldHasCellsAndEveryLetterLeadsToAMember() {
        WorldView w = world(2027);
        List<TownView> towns = w.towns();
        VigilCells v = VigilCells.plan(towns, 2027);
        long fit = towns.stream().filter(t -> t.rank() != TownRank.HAMLET && t.population() >= VigilCells.FEWEST)
                .count();
        assertTrue(fit > 0, "the fixture has towns");
        assertEquals(Math.max(1, fit / VigilCells.SHARE), v.cells().size());
        for (VigilCells.Cell c : v.cells()) {
            TownView t = towns.stream().filter(x -> x.id().equals(c.town())).findFirst().orElseThrow();
            assertTrue(t.rank() != TownRank.HAMLET);
            assertTrue(c.members().size() >= VigilCells.FEWEST && c.members().size() <= VigilCells.MOST);
            assertEquals(c.members().size(), c.members().stream().distinct().count());
            c.members().forEach(m -> assertTrue(m >= 0 && m < t.population()));
        }
        assertEquals(v, VigilCells.plan(towns, 2027), "the same seed gives the same cells");

        Geo geo = Geo.of(w.lands());
        for (TownView from : towns) {
            List<VigilCells.Link> chain = v.chain(from, towns, geo, 2027);
            assertTrue(!chain.isEmpty() && chain.size() <= VigilCells.CHAIN, from.id() + ": " + chain);
            assertEquals(from.id(), chain.get(0).town());
            VigilCells.Link last = chain.get(chain.size() - 1);
            assertTrue(last.member() && v.member(last.town(), last.teller()), "ends at a member: " + chain);
            for (VigilCells.Link l : chain.subList(0, chain.size() - 1)) {
                assertFalse(l.member());
                assertFalse(v.member(l.town(), l.teller()), "a gossip is no member");
            }
            VigilCells.Cell cell = v.at(last.town()).orElseThrow();
            int prev = Integer.MAX_VALUE;
            for (VigilCells.Link l : chain) {
                TownView t = towns.stream().filter(x -> x.id().equals(l.town())).findFirst().orElseThrow();
                int hops = geo.hops(t.land(), cell.land());
                assertTrue(hops < prev || l == last, "each link nearer: " + chain);
                prev = hops;
            }
        }
    }

    /** A live world's cells (#2119): one town in three, the same answer however many towns the world gains. */
    @Test
    void aTownHidesACellByItsOwnNumberAlone() {
        int hidden = 0;
        for (long town = 0; town < 3_000; town++) {
            if (VigilCells.hides(2027, town)) hidden++;
            assertEquals(VigilCells.hides(2027, town), VigilCells.hides(2027, town));
        }
        assertTrue(hidden > 850 && hidden < 1_150, "about one in three: " + hidden);
        assertEquals(VigilCells.FEWEST, VigilCells.size(3));
        assertEquals(2, VigilCells.size(60));
        assertEquals(VigilCells.MOST, VigilCells.size(400));
    }
}

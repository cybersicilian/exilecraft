package com.cybersicilian.exile.rules.realm;

import com.cybersicilian.exile.rules.realm.codec.RealmCodec;
import com.cybersicilian.exile.rules.realm.event.Apply;
import com.cybersicilian.exile.rules.realm.history.History;
import com.cybersicilian.exile.rules.realm.model.RealmState;
import com.cybersicilian.exile.rules.realm.world.WorldView;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** Snapshot in, events out: deterministic per seed, foldable, and serialisable for a remote simulator. */
class RealmContractTest {
    private static History.Outcome warm(long seed, int years) {
        RealmFixture.Setup f = RealmFixture.setup(seed, 40);
        return History.run(f.genesis(), f.world(), f.config(), years, (r, w) -> { });
    }

    @Test
    void sameSnapshotAndSeedGiveTheSameTurn() {
        for (long seed = 1; seed <= 10; seed++) {
            History.Outcome o = warm(seed, 40);
            TurnConfig c = RealmFixture.config(seed);
            TurnResult a = WorldTurn.run(o.state(), o.world(), c);
            TurnResult b = WorldTurn.run(o.state(), o.world(), c);
            assertEquals(a, b, "seed " + seed);
            assertEquals(a.next(), Apply.fold(o.state(), a.events()), "fold == next, seed " + seed);
            assertEquals(o.state().turn(), a.baseTurn());
            assertEquals(c.hash(), a.configHash());
        }
    }

    @Test
    void sameSeedGivesTheSameHistory() {
        for (long seed = 1; seed <= 5; seed++) {
            assertEquals(warm(seed, 60), warm(seed, 60), "seed " + seed);
        }
        assertNotEquals(warm(1, 60).state(), warm(2, 60).state(), "different seeds differ");
    }

    @Test
    void codecRoundTripsStateWorldConfigAndResult() {
        History.Outcome o = warm(3, 80);
        TurnConfig c = RealmFixture.config(3);
        RealmState back = RealmCodec.decode(RealmCodec.encode(o.state()));
        assertEquals(o.state(), back);
        WorldView w = RealmCodec.decodeWorld(RealmCodec.encode(o.world()));
        assertEquals(o.world(), w);
        TurnConfig c2 = RealmCodec.decodeConfig(RealmCodec.encode(c));
        assertEquals(c, c2);
        assertEquals(c.hash(), c2.hash());
        TurnResult r = WorldTurn.run(o.state(), o.world(), c);
        assertEquals(r, WorldTurn.run(back, w, c2), "same result after a round trip");
        assertEquals(r, RealmCodec.decodeResult(RealmCodec.encode(r)));
    }

    @Test
    @SuppressWarnings("unchecked")
    void codecMigratesVersionZeroAndRejectsDisorder() {
        RealmState s = warm(4, 20).state();
        Map<String, Object> tree = new LinkedHashMap<>(RealmCodec.encode(s));
        tree.put("version", 0);
        List<Object> holdings = new ArrayList<>();
        for (Object o : (List<Object>) tree.get("holdings")) {
            Map<String, Object> h = new LinkedHashMap<>((Map<String, Object>) o);
            h.remove("outgrowSeasons");
            holdings.add(h);
        }
        tree.put("holdings", holdings);
        List<Object> people = new ArrayList<>();
        for (Object o : (List<Object>) tree.get("people")) {
            Map<String, Object> p = new LinkedHashMap<>((Map<String, Object>) o);
            p.remove("ordinal");
            people.add(p);
        }
        tree.put("people", people);
        RealmState migrated = RealmCodec.decode(tree);
        assertEquals(RealmVersion.CURRENT, migrated.version());
        assertEquals(s.holdings().size(), migrated.holdings().size());
        assertTrue(migrated.people().stream().allMatch(p -> p.ordinal() == 1), "a version-1 person was the first");
        List<Object> shuffled = new ArrayList<>(holdings);
        java.util.Collections.reverse(shuffled);
        tree.put("holdings", shuffled);
        assertThrows(IllegalArgumentException.class, () -> RealmCodec.decode(tree));
    }
}

package com.cybersicilian.exile.rules.realm;

import com.cybersicilian.exile.rules.realm.calc.Geo;
import com.cybersicilian.exile.rules.realm.calc.Index;
import com.cybersicilian.exile.rules.realm.event.Cause;
import com.cybersicilian.exile.rules.realm.history.History;
import com.cybersicilian.exile.rules.realm.model.Grudge;
import com.cybersicilian.exile.rules.realm.model.Ids.GrudgeId;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.WarId;
import com.cybersicilian.exile.rules.realm.model.Pact;
import com.cybersicilian.exile.rules.realm.model.RealmState;
import com.cybersicilian.exile.rules.realm.model.War;
import com.cybersicilian.exile.rules.realm.trade.TradeLaw;
import com.cybersicilian.exile.rules.realm.trade.TradeLaw.Kind;
import com.cybersicilian.exile.rules.realm.trade.TradeLaw.Passage;
import com.cybersicilian.exile.rules.realm.trade.TradeLaw.Why;
import com.cybersicilian.exile.rules.realm.world.Land;
import com.cybersicilian.exile.rules.realm.world.WorldView;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The realms' law on the roads (TradeLaw): free, tolled or shut, by how two houses stand. */
class RealmTradeTest {
    private static final long[] SEEDS = {7, 2027};
    private static final int LANDS = 40;
    private static final int YEARS = 80;

    /** A history's records and the world they stand in. */
    private record World(RealmFixture.Setup f, RealmState s, WorldView w, Geo geo) {
        Index index(RealmState state) {
            return new Index(state, w, geo, f.config());
        }
    }

    private static World world(long seed) {
        RealmFixture.Setup f = RealmFixture.setup(seed, LANDS);
        History.Outcome o = History.run(f.genesis(), f.world(), f.config(), YEARS, (r, w) -> { });
        return new World(f, o.state(), o.world(), Geo.of(f.lands()));
    }

    @Test
    void theTollFallsAsStandingRisesAndStopsAtItsCap() {
        assertEquals(0, TradeLaw.toll(100));
        assertEquals(0, TradeLaw.toll(TradeLaw.FREE_AT));
        assertEquals(2, TradeLaw.toll(TradeLaw.FREE_AT - 1));
        assertEquals(120, TradeLaw.toll(0));
        assertEquals(TradeLaw.MOST, TradeLaw.toll(-100));
        for (int r = -99; r <= 100; r++) {
            assertTrue(TradeLaw.toll(r) <= TradeLaw.toll(r - 1), "never dearer with better standing, at " + r);
        }
        assertThrows(IllegalArgumentException.class, () -> new Passage(Kind.OPEN, 5, Why.STANDING, 0));
        assertThrows(IllegalArgumentException.class, () -> new Passage(Kind.TOLLED, 0, Why.STANDING, 0));
    }

    @Test
    void withinARealmTradeIsFreeAndEveryRealmHasANeighbourToTradeWith() {
        for (long seed : SEEDS) {
            World wd = world(seed);
            Index ix = wd.index(wd.s());
            int bordered = 0;
            for (Land a : wd.f().lands()) {
                for (Land b : wd.f().lands()) {
                    Optional<HouseId> ha = ix.realmHouse(a.id());
                    Optional<HouseId> hb = ix.realmHouse(b.id());
                    Passage p = TradeLaw.between(ix, a.id(), b.id());
                    if (ha.isEmpty() || hb.isEmpty()) assertEquals(Why.UNCLAIMED, p.why());
                    else if (ha.equals(hb)) assertEquals(new Passage(Kind.OPEN, 0, Why.SAME_REALM, 100), p);
                    else assertEquals(TradeLaw.of(ix, hb.get(), ha.get()), p, "the same law both ways");
                }
            }
            for (HouseId h : realms(ix)) bordered += TradeLaw.neighbours(ix, h).isEmpty() ? 0 : 1;
            assertTrue(bordered >= 2, "seed " + seed + ": realms that border another: " + bordered);
        }
    }

    @Test
    void warShutsTheBorderAndAnAllianceOpensIt() {
        World wd = world(SEEDS[0]);
        HouseId[] pair = neighbours(wd.index(wd.s()));
        HouseId a = pair[0];
        HouseId b = pair[1];
        RealmState calm = with(wd.s(), List.of(), List.of(), wd.s().grudges());

        RealmState war = with(calm, List.of(new War(new WarId(9_000), a, b, List.of(), List.of(), War.Casus.HOSTILITY,
                wd.index(calm).realm(b).orElseThrow().id(), 0, calm.turn(), 0, 0, Cause.GENESIS)), List.of(),
                calm.grudges());
        Passage shut = TradeLaw.of(wd.index(war), a, b);
        assertEquals(Kind.CLOSED, shut.kind());
        assertEquals(Why.WAR, shut.why());

        RealmState allied = with(calm, List.of(), List.of(new Pact(a, b, Pact.Kind.ALLIANCE, calm.turn() + 40, false)),
                calm.grudges());
        assertEquals(new Passage(Kind.OPEN, 0, Why.ALLIANCE, wd.index(allied).rel().tie(a, b)),
                TradeLaw.of(wd.index(allied), a, b));

        Passage plain = TradeLaw.of(wd.index(calm), a, b);
        assertEquals(TradeLaw.toll(plain.standing()), plain.tollPermille(), "between neighbours at peace, by standing");
    }

    @Test
    void hatredBelowTheLineIsAnEmbargo() {
        World wd = world(SEEDS[1]);
        HouseId[] pair = neighbours(wd.index(wd.s()));
        RealmState calm = with(wd.s(), List.of(), List.of(), wd.s().grudges());
        List<Grudge> hot = new ArrayList<>(calm.grudges());
        int next = calm.grudges().stream().mapToInt(g -> g.id().v()).max().orElse(0) + 1;
        for (int i = 0; i < 3; i++) {
            hot.add(new Grudge(new GrudgeId(next++), pair[0], pair[1], Grudge.Tag.KIN_SLAIN, 100, Optional.empty(),
                    calm.turn(), Cause.GENESIS));
            hot.add(new Grudge(new GrudgeId(next++), pair[1], pair[0], Grudge.Tag.SACKED, 100, Optional.empty(),
                    calm.turn(), Cause.GENESIS));
        }
        Passage p = TradeLaw.of(wd.index(with(calm, List.of(), List.of(), hot)), pair[0], pair[1]);
        assertEquals(Kind.CLOSED, p.kind());
        assertEquals(Why.EMBARGO, p.why());
        assertTrue(p.standing() <= TradeLaw.EMBARGO_AT);
    }

    @Test
    void theLawIsReadFromTheRecordsAlone() {
        World wd = world(SEEDS[0]);
        for (HouseId h : realms(wd.index(wd.s()))) {
            Map<HouseId, Passage> once = TradeLaw.neighbours(wd.index(wd.s()), h);
            assertEquals(once, TradeLaw.neighbours(wd.index(wd.s()), h));
            assertFalse(once.containsKey(h), "a realm is not its own neighbour");
        }
    }

    /** The houses that hold a realm, in id order. */
    private static List<HouseId> realms(Index ix) {
        return ix.tops().stream().map(ix::houseOf).flatMap(Optional::stream).distinct().sorted().toList();
    }

    /** Two realms that border each other. */
    private static HouseId[] neighbours(Index ix) {
        for (HouseId h : realms(ix)) {
            for (HouseId o : TradeLaw.neighbours(ix, h).keySet()) return new HouseId[]{h, o};
        }
        throw new AssertionError("no two realms border each other");
    }

    /** The records with these wars, pacts and grudges in place of their own. */
    private static RealmState with(RealmState s, List<War> wars, List<Pact> pacts, List<Grudge> grudges) {
        return new RealmState(s.version(), s.turn(), s.nextId(), s.holdings(), s.houses(), s.people(), s.lineages(),
                s.claims(), grudges, wars, pacts, s.pending(), s.artifacts(), s.sites(), s.beasts(), s.plots(),
                s.deJure());
    }
}

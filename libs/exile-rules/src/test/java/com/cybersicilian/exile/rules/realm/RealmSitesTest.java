package com.cybersicilian.exile.rules.realm;

import com.cybersicilian.exile.rules.realm.calc.Geo;
import com.cybersicilian.exile.rules.realm.calc.Index;
import com.cybersicilian.exile.rules.realm.codec.RealmCodec;
import com.cybersicilian.exile.rules.realm.event.Cause;
import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.HamletFounded;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.PersonDied;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.SiegeSettled;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.SiteFell;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.SiteMade;
import com.cybersicilian.exile.rules.realm.history.History;
import com.cybersicilian.exile.rules.realm.history.SyntheticTowns;
import com.cybersicilian.exile.rules.realm.model.Artifact;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.Ids.SiteId;
import com.cybersicilian.exile.rules.realm.model.Ids.TownId;
import com.cybersicilian.exile.rules.realm.model.Ids.WarId;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.model.RealmState;
import com.cybersicilian.exile.rules.realm.model.Site;
import com.cybersicilian.exile.rules.realm.model.Site.Kind;
import com.cybersicilian.exile.rules.realm.model.War;
import com.cybersicilian.exile.rules.realm.people.Culture;
import com.cybersicilian.exile.rules.realm.world.Feature;
import com.cybersicilian.exile.rules.realm.world.Land;
import org.junit.jupiter.api.Test;

import java.util.*;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Places from lore (#1633, docs/lore-generation.md rules 2 and 3): every event with a place names a site, every site
 * the history made has the event that made it, and every site lies on its kind's feature. Seats and hamlets take their
 * slots, mines their ore, battlefields the crossings wars came in by, towers the passes and fords held, crypts their
 * house's land, ruins the towns razed. Lawfulness every turn (fold == next, with the sites) is
 * {@code RealmPlacesTest.featuredHistoryIsLawfulEveryTurn}.
 */
class RealmSitesTest {
    private static final int YEARS = 300;

    record Run(RealmFixture.Setup f, List<RealmEvent> events, RealmState end) {
        <E extends RealmEvent> List<E> all(Class<E> k) {
            return events.stream().filter(k::isInstance).map(k::cast).toList();
        }

        Land land(LandId id) {
            return f.lands().stream().filter(l -> l.id().equals(id)).findFirst().orElseThrow();
        }

        Map<Integer, Site> sites() {
            return end.sites().stream().collect(Collectors.toMap(s -> s.id().v(), s -> s));
        }
    }

    private static final Map<Long, Run> RUNS = new HashMap<>();

    static synchronized Run run(long seed) {
        return RUNS.computeIfAbsent(seed, s -> {
            RealmFixture.Setup f = FeaturedFixture.setup(s, 40);
            List<RealmEvent> events = new ArrayList<>();
            History.Outcome o = History.run(f.genesis(), f.world(), f.config(), YEARS, (r, w) -> events.addAll(r.events()));
            return new Run(f, events, o.state());
        });
    }

    @Test
    void everyEventWithAPlaceNamesASite() {
        for (long seed : new long[]{1, 2}) {
            Run r = run(seed);
            Map<Integer, Site> sites = r.sites();
            for (RealmEvent e : r.events()) {
                if (e.where().equals(LandId.NONE)) {
                    assertTrue(e.head().site().isEmpty(), "nowhere names no site: " + e);
                    continue;
                }
                assertTrue(e.head().site().isPresent(), "a placed event names its site: " + e);
                Site s = sites.get(e.head().site().get().v());
                assertNotNull(s, "the site is in the ledger: " + e);
                assertEquals(e.where(), s.land(), "the site is on the event's land: " + e);
            }
        }
    }

    @Test
    void everySiteHasTheEventThatMadeIt() {
        for (long seed : new long[]{1, 2}) {
            Run r = run(seed);
            Set<Long> ids = r.events().stream().map(RealmEvent::id).collect(Collectors.toSet());
            Map<Integer, SiteMade> made = new HashMap<>();
            for (SiteMade m : r.all(SiteMade.class)) assertNull(made.put(m.site().id().v(), m), "made once: " + m);
            for (Site s : r.end().sites()) {
                if (s.made().eventId() < 0) {
                    assertTrue(Set.of(Kind.SEAT, Kind.MINE, Kind.ORDER_HOUSE).contains(s.kind()), "genesis: " + s);
                    continue;
                }
                assertTrue(made.containsKey(s.id().v()), "SiteMade for " + s);
                assertTrue(ids.contains(s.made().eventId()), "its cause is in the history: " + s);
                assertEquals(s.made(), made.get(s.id().v()).head().causes().get(0));
                long named = r.events().stream().filter(e -> e.head().site().equals(Optional.of(s.id()))).count();
                assertTrue(named >= 1, "something happened at " + s);
            }
        }
    }

    @Test
    void everySiteLiesOnItsKindsFeature() {
        for (long seed : new long[]{1, 2}) {
            Run r = run(seed);
            for (Site s : r.end().sites()) {
                Land land = r.land(s.land());
                Optional<Feature.Kind> fk = s.feature().map(i -> land.feature(i).kind());
                Culture cu = r.f().config().culture(s.builder());
                switch (s.kind()) {
                    case SEAT, HAMLET, ORDER_HOUSE -> {
                        assertTrue(s.slot().isPresent(), "a settlement takes a slot: " + s);
                        Land.SiteSlot slot = land.freeSites().stream().filter(x -> x.index() == s.slot().get())
                                .findFirst().orElseThrow();
                        assertEquals(slot.feature(), s.feature(), "at its slot's feature: " + s);
                        if (s.kind() == Kind.ORDER_HOUSE) {
                            assertTrue(fk.map(k -> cu.wants(k) > 0).orElse(true), "an order where it wants: " + s);
                        }
                    }
                    case MINE -> assertEquals(Optional.of(Feature.Kind.ORE), fk, "a mine on ore: " + s);
                    case BATTLEFIELD -> assertTrue(land.links().stream().anyMatch(l -> l.feature().equals(s.feature())),
                            "a battlefield at a crossing into its land: " + s);
                    case WATCHTOWER -> assertTrue(fk.equals(Optional.of(Feature.Kind.PASS))
                            || fk.equals(Optional.of(Feature.Kind.FORD)), "a tower over a pass or ford: " + s);
                    case TOMB -> assertTrue(fk.isEmpty() || fk.equals(Optional.of(Feature.Kind.CAVE)),
                            "a crypt in a cave or by the town: " + s);
                }
            }
        }
    }

    @Test
    void foundingsSiegesAndDeathsLeaveTheirSites() {
        Run r = run(1);
        Map<Integer, Site> sites = r.sites();
        for (HamletFounded h : r.all(HamletFounded.class)) {
            Site s = sites.get(h.head().site().orElseThrow().v());
            assertEquals(Kind.HAMLET, s.kind(), "a founding names its hamlet");
            assertEquals(Optional.of(h.site()), s.slot());
            assertEquals(h.cause(), s.made());
        }
        for (SiegeSettled e : r.all(SiegeSettled.class)) {
            Site s = sites.get(e.head().site().orElseThrow().v());
            if (e.head().feature().isPresent()) assertEquals(Kind.BATTLEFIELD, s.kind(), "fought at its field: " + e);
            else assertTrue(s.settlement(), "fought at the town: " + e);
        }
        for (PersonDied d : r.all(PersonDied.class)) {
            if (d.salience() < 40 || d.death() == RealmEvent.Death.WAR || d.where().equals(LandId.NONE)) continue;
            Site s = sites.get(d.head().site().orElseThrow().v());
            assertEquals(Kind.TOMB, s.kind(), "a title-holder is buried: " + d);
        }
        for (SiteFell f : r.all(SiteFell.class)) {
            Site s = sites.get(f.site().v());
            assertTrue(s.settlement() && !s.standing(), "a razed town is a ruin: " + s);
            assertEquals(Site.How.RAZED, s.fell().orElseThrow().how());
        }
        long razed = r.all(SiegeSettled.class).stream().filter(e -> e.outcome() == RealmEvent.Outcome.RAZED).count();
        assertEquals(razed, r.all(SiteFell.class).size(), "every razing leaves a ruin");
        for (Artifact a : r.end().artifacts()) {
            if (a.lostAt().isPresent()) assertTrue(a.lostIn().isPresent(), "a lost heirloom lies in a site: " + a);
        }
    }

    /** Neither featured seed razes a town, so a hand-built war does: the Hollowed sack a hamlet of two. */
    @Test
    void aRazedHamletFallsToARuinThatItsLandsEventsThenName() {
        Hand h = new Hand(RealmFixture.config(1), 3);
        HouseId att = h.house(RealmFixture.HOLLOWED);
        HouseId def = h.house(RealmFixture.SETTLER);
        Person a = h.adult(att);
        Person d = h.adult(def);
        Person cadet = h.adult(def);
        h.barony(0, a, null, 0, 0);
        Holding duchy = h.duchy(d);
        h.barony(1, d, duchy, 50, 100);
        h.barony(2, cadet, duchy, 50, 100);
        h.town(0, 1000);
        h.town(1, 0);
        h.towns.add(SyntheticTowns.town(new TownId(9), new LandId(2), 2, 100, 950, false, false));
        Site hamlet = new Site.Plan(Kind.HAMLET, new LandId(2), Optional.of(0), Optional.empty(), RealmFixture.SETTLER,
                Optional.of(def)).make(new SiteId(h.nextId()), new Cause(1, Hand.TURN - 40));
        h.sites.add(hamlet);
        h.wars.add(new War(new WarId(h.nextId()), att, def, List.of(), List.of(), War.Casus.CONQUEST, duchy.id(), 0,
                Hand.TURN - 1, 0, 0, new Cause(2, Hand.TURN - 1)));
        TurnResult r = WorldTurn.run(h.state(), h.world(), h.config);
        SiegeSettled siege = r.events().stream().filter(e -> e instanceof SiegeSettled).map(e -> (SiegeSettled) e)
                .findFirst().orElseThrow();
        assertEquals(RealmEvent.Outcome.RAZED, siege.outcome());
        assertEquals(Optional.of(hamlet.id()), siege.head().site(), "the siege is at the hamlet");
        SiteFell fell = r.events().stream().filter(e -> e instanceof SiteFell).map(e -> (SiteFell) e).findFirst()
                .orElseThrow();
        assertEquals(hamlet.id(), fell.site());
        assertEquals(List.of(siege.cause()), fell.head().causes());
        Site ruin = r.next().sites().stream().filter(s -> s.id().equals(hamlet.id())).findFirst().orElseThrow();
        assertEquals(Optional.of(new Site.Fall(fell.cause(), Site.How.RAZED)), ruin.fell());
        Index ix = new Index(r.next(), h.world(), Geo.of(h.lands), h.config);
        assertEquals(Optional.of(ruin), ix.sites().dwelling(new LandId(2)), "the land's events now name the ruin");
    }

    @Test
    void theHistoryLeavesEveryKindOfSite() {
        Map<Kind, Integer> kinds = new EnumMap<>(Kind.class);
        for (long seed : new long[]{1, 2}) {
            for (Site s : run(seed).end().sites()) kinds.merge(s.kind(), 1, Integer::sum);
        }
        for (Kind k : Kind.values()) assertTrue(kinds.getOrDefault(k, 0) > 0, "some " + k + " in " + kinds);
    }

    @Test
    void theLedgerSurvivesTheCodecAndOldDataStartsEmpty() {
        RealmState end = run(1).end();
        assertEquals(end, RealmCodec.decode(RealmCodec.encode(end)));
        Map<String, Object> old = new LinkedHashMap<>(RealmCodec.encode(end));
        old.put("version", 2);
        old.remove("sites");
        RealmState migrated = RealmCodec.decode(old);
        assertTrue(migrated.sites().isEmpty());
        assertEquals(RealmVersion.CURRENT, migrated.version());
    }

    @Test
    void aGazetteer() {
        Run r = run(1);
        Map<Kind, Long> kinds = r.end().sites().stream().collect(Collectors.groupingBy(Site::kind, () -> new EnumMap<>(Kind.class),
                Collectors.counting()));
        long ruins = r.end().sites().stream().filter(s -> !s.standing()).count();
        Map<Integer, Long> at = r.events().stream().filter(e -> e.head().site().isPresent())
                .collect(Collectors.groupingBy(e -> e.head().site().get().v(), Collectors.counting()));
        System.out.println("Sites after " + YEARS + " years (seed 1): " + kinds + ", " + ruins + " ruined");
        r.end().sites().stream().sorted(Comparator.comparingLong(s -> -at.getOrDefault(s.id().v(), 0L))).limit(8)
                .forEach(s -> System.out.println("  " + s.kind() + " #" + s.id().v() + " on land " + s.land().v()
                        + s.feature().map(i -> " at " + r.land(s.land()).feature(i).kind()).orElse("")
                        + ", built by " + s.builder().v() + ", " + at.getOrDefault(s.id().v(), 0L) + " events"
                        + (s.standing() ? "" : ", fell turn " + s.fell().get().by().turn())));
    }
}

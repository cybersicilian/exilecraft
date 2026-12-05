package com.cybersicilian.exile.rules.realm;

import com.cybersicilian.exile.rules.realm.calc.Geo;
import com.cybersicilian.exile.rules.realm.calc.Index;
import com.cybersicilian.exile.rules.realm.calc.SiteNames;
import com.cybersicilian.exile.rules.realm.codec.RealmCodec;
import com.cybersicilian.exile.rules.names.Peoples;
import com.cybersicilian.exile.rules.realm.event.Cause;
import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.HamletFounded;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.PersonDied;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.SiegeSettled;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.SiteFell;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.SiteMade;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.SiteRenamed;
import com.cybersicilian.exile.rules.realm.history.History;
import com.cybersicilian.exile.rules.realm.history.SyntheticTowns;
import com.cybersicilian.exile.rules.realm.model.Artifact;
import com.cybersicilian.exile.rules.realm.model.Beast;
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
import com.cybersicilian.exile.rules.realm.world.WorldView;
import com.cybersicilian.exile.rules.story.Director;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.LongStream;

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

    record Run(RealmFixture.Setup f, List<RealmEvent> events, RealmState end, WorldView world) {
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
            return new Run(f, events, o.state(), o.world());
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
                SiteMade m = made.get(s.id().v());
                assertEquals(s.made(), m.head().causes().isEmpty() ? m.cause() : m.head().causes().get(0),
                        "made by its cause, or a deed by its own SiteMade: " + s);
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
                if (s.kind() == Kind.LAIR) {
                    assertEquals(Beast.WILD, s.builder(), "no people built a lair: " + s);
                    continue;
                }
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
                    case TOMB, VAULT -> assertTrue(fk.isEmpty() || fk.equals(Optional.of(Feature.Kind.CAVE)),
                            "a crypt or vault in a cave or by the town: " + s);
                    case ROAD, BRIDGE -> {
                        Land.Link link = land.link(s.to().orElseThrow()).orElseThrow();
                        assertEquals(link.feature(), s.feature(), "a road over the crossing between its lands: " + s);
                        assertNotEquals(Land.Crossing.SEA, link.crossing());
                        assertEquals(s.kind() == Kind.BRIDGE, link.crossing() == Land.Crossing.BRIDGE, "a bridge at a bridge: " + s);
                        assertTrue(s.land().compareTo(s.to().get()) < 0, "one road a pair, from the lower land: " + s);
                    }
                    case SHRINE -> assertTrue(fk.map(k -> cu.wants(k) > 0).orElse(false), "a shrine where its people want: " + s);
                    case CAMP -> {
                        assertTrue(s.feature().isEmpty() && s.house().isPresent(), "a camp is a house's: " + s);
                        assertTrue(r.end().sites().stream().anyMatch(t -> t.settlement() && t.land().equals(s.land())
                                && t.house().equals(s.house())), "beside a town its house built: " + s);
                    }
                }
            }
        }
    }

    /**
     * #1949 (Ian, 2026-12-03: "Settlements in the same realm should be generally connected to each other, feeding in
     * to the capital of the parent"): in every realm whose settled lands one landmass holds, the roads join them all.
     */
    @Test
    void aRealmsSettlementsAreJoinedByRoad() {
        int realms = 0;
        for (long seed : new long[]{1, 2}) {
            Run r = run(seed);
            Geo geo = Geo.of(r.f().lands());
            Index ix = new Index(r.end(), r.world(), geo, r.f().config());
            Set<LandId> settled = r.end().sites().stream().filter(s -> s.settlement() && s.standing())
                    .map(Site::land).collect(Collectors.toSet());
            Map<LandId, Set<LandId>> roads = new HashMap<>();
            for (Site s : r.end().sites()) {
                if (s.kind() != Kind.ROAD && s.kind() != Kind.BRIDGE) continue;
                roads.computeIfAbsent(s.land(), k -> new HashSet<>()).add(s.to().orElseThrow());
                roads.computeIfAbsent(s.to().orElseThrow(), k -> new HashSet<>()).add(s.land());
            }
            for (Holding top : ix.tops()) {
                List<LandId> lands = ix.lands(top).stream().filter(settled::contains).toList();
                if (lands.size() < 2 || lands.stream().anyMatch(l -> geo.roadHops(lands.get(0), l) == Geo.FAR)) continue;
                Set<LandId> reached = new HashSet<>(List.of(lands.get(0)));
                ArrayDeque<LandId> q = new ArrayDeque<>(reached);
                while (!q.isEmpty()) {
                    for (LandId nb : roads.getOrDefault(q.poll(), Set.of())) if (reached.add(nb)) q.add(nb);
                }
                for (LandId l : lands) assertTrue(reached.contains(l), "seed " + seed + ": " + l + " is off the roads of " + top.id());
                realms++;
            }
        }
        assertTrue(realms > 0, "some realm had two settled lands on one landmass");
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
            assertFalse(s.standing());
            assertEquals(f.how(), s.fell().orElseThrow().how());
            switch (f.how()) {
                case RAZED, RAVAGED -> assertTrue(s.settlement(), "a razed or ravaged town is a ruin: " + s);
                case ABANDONED -> assertEquals(Kind.CAMP, s.kind(), "only camps are abandoned: " + s);
                case CLEARED -> assertEquals(Kind.LAIR, s.kind(), "only lairs are cleared: " + s);
            }
        }
        long razed = r.all(SiegeSettled.class).stream().filter(e -> e.outcome() == RealmEvent.Outcome.RAZED).count();
        assertEquals(razed, r.all(SiteFell.class).stream().filter(f -> f.how() == Site.How.RAZED).count(),
                "every razing leaves a ruin");
        for (Artifact a : r.end().artifacts()) {
            if (a.lostAt().isPresent()) assertTrue(a.lostIn().isPresent(), "a lost heirloom lies in a site: " + a);
        }
    }

    /** The chain step by step in a hand-built war: the Hollowed sack a hamlet of two. */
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

    /**
     * #1700: a sacking people burns other peoples' villages and hamlets it sacks, and a realm resettles its emptied
     * land. Every ruin is a settlement razed by a siege or ravaged by a beast, and no one builds on a ruin within
     * memory. How many there are is the seed's luck, so the count is {@link #sixteenHistoriesLeaveAHandfulOfRuinsEach}.
     */
    @Test
    void ruinsFallToASiegeOrABeastAndNoOneBuildsOnAFreshOne() {
        int memory = Director.Config.defaults().memoryYears() * 4;
        for (long seed : new long[]{1, 2, 3}) {
            Run r = run(seed);
            Map<Long, RealmEvent> byId = new HashMap<>();
            r.events().forEach(e -> byId.put(e.id(), e));
            for (Site ruin : r.end().sites().stream().filter(s -> s.settlement() && !s.standing()).toList()) {
                Site.Fall f = ruin.fell().orElseThrow();
                RealmEvent why = byId.get(((SiteFell) byId.get(f.by().eventId())).head().causes().get(0).eventId());
                if (f.how() == Site.How.RAZED) {
                    assertTrue(why instanceof SiegeSettled ss && ss.outcome() == RealmEvent.Outcome.RAZED, "razed by a siege: " + ruin);
                } else {
                    assertEquals(Site.How.RAVAGED, f.how(), "a town falls to a siege or a beast: " + ruin);
                    assertTrue(why instanceof RealmEvent.BeastRaided b && b.razed(), "ravaged by a beast: " + ruin);
                }
            }
            Map<String, Site> last = new HashMap<>();
            for (Site s : r.end().sites()) {
                if (!s.settlement() || s.slot().isEmpty()) continue;
                Site old = last.put(s.land().v() + ":" + s.slot().get(), s);
                assertTrue(old == null || old.fell().filter(f -> s.made().turn() - f.by().turn() > memory).isPresent(),
                        "built on a fresh ruin or a standing town: " + s);
            }
        }
    }

    /** One featured history's ruins: those nothing stands over, those fallen within memory, lands resettled. */
    record Ruins(long seed, long ruins, long recent, int resettled) {
    }

    /**
     * #1730: how many ruins a history leaves is chaotic (moving the memory cutoff by one season took seed 1 from 7 to
     * 18), so it is held over sixteen featured worlds, not per seed: a handful each on average, at least one within
     * the director's memory somewhere, and some realm going back to its ruined land. Ruins come from the sacking
     * people's wins over strangers' villages and hamlets, so a world whose sackers meet only grown towns, or fight
     * mostly each other, leaves few (docs/progression/DESIGN-CALLS.md § "Ruins in the history").
     */
    @Test
    void sixteenHistoriesLeaveAHandfulOfRuinsEach() {
        int memory = Director.Config.defaults().memoryYears() * 4;
        List<Ruins> all = LongStream.rangeClosed(1, 16).parallel().mapToObj(s -> ruins(s, memory)).toList();
        all.forEach(t -> System.out.println("ruins, " + t));
        long total = all.stream().mapToLong(Ruins::ruins).sum();
        assertTrue(total >= 2 * all.size() && total <= 10L * all.size(), "two to ten ruins a world: " + total);
        assertTrue(all.stream().anyMatch(t -> t.recent() > 0), "a ruin within memory in some world");
        assertTrue(all.stream().anyMatch(t -> t.resettled() > 0), "some realm went back to its ruined land");
    }

    private static Ruins ruins(long seed, int memory) {
        RealmFixture.Setup f = FeaturedFixture.setup(seed, 40);
        List<HamletFounded> founded = new ArrayList<>();
        RealmState end = History.run(f.genesis(), f.world(), f.config(), YEARS, (r, w) -> r.events().stream()
                .filter(HamletFounded.class::isInstance).map(HamletFounded.class::cast).forEach(founded::add)).state();
        List<Site> fallen = end.sites().stream().filter(s -> s.settlement() && !s.standing()).toList();
        long ruins = fallen.stream().filter(s -> end.sites().stream().noneMatch(t -> t.settlement() && t.standing()
                && t.land().equals(s.land()) && t.slot().equals(s.slot()))).count();
        long recent = fallen.stream().filter(s -> end.turn() - s.fell().get().by().turn() <= memory).count();
        Set<Integer> held = new HashSet<>();
        f.genesis().holdings().forEach(h -> held.add(h.id().v()));
        int resettled = 0;
        for (HamletFounded h : founded) {
            boolean ruined = fallen.stream().anyMatch(x -> x.land().equals(h.land()) && x.fell().get().by().turn() < h.turn());
            if (ruined && held.contains(h.barony().id().v())) resettled++;
            held.add(h.barony().id().v());
        }
        return new Ruins(seed, ruins, recent, resettled);
    }

    @Test
    void namesCarryTheirPeopleAndTheirSeason() {
        for (long seed : new long[]{1, 2}) {
            Run r = run(seed);
            for (Site s : r.end().sites()) {
                assertEquals(s.kind().named(), !s.names().isEmpty(), "named kinds bear names: " + s);
                if (s.names().isEmpty()) continue;
                assertEquals(new Site.Name(s.builder(), s.made().turn()), s.names().get(0), "its builders named it: " + s);
            }
            Map<Long, RealmEvent> byId = new HashMap<>();
            r.events().forEach(e -> byId.put(e.id(), e));
            for (SiteRenamed n : r.all(SiteRenamed.class)) {
                RealmEvent why = byId.get(n.head().causes().get(0).eventId());
                assertTrue(why instanceof SiegeSettled ss && ss.outcome() == RealmEvent.Outcome.TAKEN, "renamed by a taking: " + n);
                assertEquals(n.turn(), n.name().turn());
            }
        }
        Path data = Path.of("../../mods/exile-core/src/main/resources/data/exile_core/exile/naming");
        if (!Files.isDirectory(data)) return;
        Peoples peoples = Peoples.load(data);
        Run r = run(1);
        for (Site s : r.end().sites()) {
            if (s.names().isEmpty() || peoples.culture(s.namer().v()).isEmpty()) continue;
            assertFalse(SiteNames.current(peoples, r.f().config().seed(), s).isBlank(), "spelled: " + s);
            assertEquals(SiteNames.current(peoples, r.f().config().seed(), s), SiteNames.current(peoples, r.f().config().seed(), s));
        }
    }

    @Test
    void exilesCampBesideTheTownTheyBuiltUntilTheyHoldLandOrDieOut() {
        for (long seed : new long[]{1, 2}) {
            Run r = run(seed);
            Index ix = new Index(r.end(), r.world(), Geo.of(r.f().lands()), r.f().config());
            for (Site s : r.end().sites()) {
                if (s.kind() != Kind.CAMP || !s.standing()) continue;
                HouseId h = s.house().orElseThrow();
                assertTrue(ix.house(h).living() && ix.realm(h).isEmpty(), "a standing camp's house is landless: " + s);
            }
            long pitched = r.all(SiteMade.class).stream().filter(m -> m.site().kind() == Kind.CAMP).count();
            assertTrue(pitched > 0, "some house was driven out on seed " + seed);
        }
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
    @SuppressWarnings("unchecked")
    void theLedgerSurvivesTheCodecAndOldDataStartsEmpty() {
        RealmState end = run(1).end();
        assertEquals(end, RealmCodec.decode(RealmCodec.encode(end)));
        Map<String, Object> old = new LinkedHashMap<>(RealmCodec.encode(end));
        old.put("version", 2);
        old.remove("sites");
        RealmState migrated = RealmCodec.decode(old);
        assertTrue(migrated.sites().isEmpty());
        assertEquals(RealmVersion.CURRENT, migrated.version());
        Map<String, Object> v3 = new LinkedHashMap<>(RealmCodec.encode(end));
        v3.put("version", 3);
        List<Object> unnamed = new ArrayList<>();
        for (Object o : (List<?>) v3.get("sites")) {
            Map<String, Object> m = new LinkedHashMap<>((Map<String, Object>) o);
            m.remove("names");
            unnamed.add(m);
        }
        v3.put("sites", unnamed);
        RealmState v3up = RealmCodec.decode(v3);
        assertEquals(end.sites().size(), v3up.sites().size());
        assertTrue(v3up.sites().stream().allMatch(x -> x.names().isEmpty()), "version 3 sites bore no names");
    }

    @Test
    void aGazetteer() {
        Run r = run(1);
        Map<Kind, Long> kinds = r.end().sites().stream().collect(Collectors.groupingBy(Site::kind, () -> new EnumMap<>(Kind.class),
                Collectors.counting()));
        long ruins = r.end().sites().stream().filter(s -> !s.standing()).count();
        Path data = Path.of("../../mods/exile-core/src/main/resources/data/exile_core/exile/naming");
        Peoples peoples = Files.isDirectory(data) ? Peoples.load(data) : Peoples.EMPTY;
        long seed = r.f().config().seed();
        System.out.println("Renamed: " + r.all(SiteRenamed.class).size() + "; some names: " + r.end().sites().stream()
                .filter(s -> !s.names().isEmpty()).limit(12).map(s -> SiteNames.current(peoples, seed, s) + " ("
                        + s.kind().name().toLowerCase() + ", " + s.namer().v() + ")").toList());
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

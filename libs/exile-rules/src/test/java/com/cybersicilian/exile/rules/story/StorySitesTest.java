package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.realm.FeaturedFixture;
import com.cybersicilian.exile.rules.realm.RealmFixture;
import com.cybersicilian.exile.rules.realm.event.Cause;
import com.cybersicilian.exile.rules.realm.event.Head;
import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.SiegeSettled;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.SiteFell;
import com.cybersicilian.exile.rules.realm.history.History;
import com.cybersicilian.exile.rules.realm.model.House;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.WarId;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.model.RealmState;
import com.cybersicilian.exile.rules.realm.model.Site;
import com.cybersicilian.exile.rules.realm.world.TownView;
import com.cybersicilian.exile.rules.realm.world.WorldView;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * #1680: the site ledger gives the director places. Over featured histories (lands with caves, fords, marsh and a
 * crater), leads are pinned to tombs, battlefields and vaults, and beasts that still raid are bounties; every such
 * lead builds into a questline that passes {@link Checks}, every site and beast it names resolves, and the director
 * plans with them and rejects none. These histories raze no town (their towns outgrow hamlets, #1700), so a ruin's
 * board job is checked on one ruin made by hand.
 */
class StorySitesTest {
    private static final int YEARS = 300;
    private static final long[] SEEDS = {1, 2, 3};
    /** Whether a beast still lives at year 300 is the seed's luck (about half of them, with plots or without,
     * #1697), so bounties are looked for over more seeds. */
    private static final long[] BOUNTY_SEEDS = {1, 2, 3, 4, 5, 6};
    private static final Map<Long, StoryWorld> WORLDS = new HashMap<>();

    static synchronized StoryWorld world(long seed) {
        return WORLDS.computeIfAbsent(seed, s -> {
            RealmFixture.Setup f = FeaturedFixture.setup(s, 40);
            List<RealmEvent> all = new ArrayList<>();
            History.Outcome end = History.run(f.genesis(), f.world(), f.config(), YEARS, (r, x) -> all.addAll(r.events()));
            return new StoryWorld(end.state(), end.world(), f.config(), all);
        });
    }

    /** What a questline's place is: its site's kind, or RUIN for a fallen town. */
    private static String kind(Site s) {
        return s.settlement() && !s.standing() ? "RUIN" : s.kind().name();
    }

    @Test
    void everySiteKindTheLedgerHoldsGivesAQuestline() {
        Director.Config cfg = Director.Config.defaults();
        Map<String, String> sample = new TreeMap<>();
        Map<String, Integer> counts = new TreeMap<>();
        for (long seed : SEEDS) {
            StoryWorld w = world(seed);
            Choices choices = Choices.seeded(seed);
            for (Lead l : Hooks.find(w, cfg)) {
                Optional<Ref> site = l.role(Role.SITE);
                if (site.isEmpty()) continue;
                Site s = w.site(((Ref.SiteRef) site.get()).id()).orElseThrow();
                assertTrue(SiteLeads.storied(s), "a place worth going to: " + l.subject() + " " + s);
                Questline q = Arcs.build(l, choices.shape(l), w, cfg);
                assertEquals(List.of(), Checks.check(q, w), q.id());
                for (Ref r : q.refs()) assertTrue(w.resolves(r), q.id() + " names " + r);
                assertTrue(q.undertakings().stream().flatMap(u -> u.stages().stream())
                        .flatMap(st -> st.objectives().stream()).anyMatch(o -> o.target().equals(site.get()))
                        || q.endings().stream().flatMap(e -> e.objectives().stream())
                        .anyMatch(o -> o.target().equals(site.get())), "the story goes to its place: " + q.id());
                counts.merge(kind(s), 1, Integer::sum);
                sample.putIfAbsent(kind(s), Outline.render(q, w));
            }
        }
        System.out.println("Site leads over seeds 1-3: " + counts);
        sample.forEach((k, v) -> System.out.println("== " + k + " ==\n" + v));
        for (String k : List.of("TOMB", "BATTLEFIELD", "VAULT", "LAIR")) {
            assertTrue(counts.getOrDefault(k, 0) > 0, "a questline at a " + k + ": " + counts);
        }
    }

    @Test
    void aRuinWithinMemoryIsABoardJobForTheNearestTown() {
        StoryWorld base = world(1);
        Site hamlet = base.s.sites().stream().filter(x -> x.kind() == Site.Kind.HAMLET && x.standing()).findFirst()
                .orElseThrow();
        TownView gone = base.w.towns().stream().filter(t -> t.land().equals(hamlet.land())).findFirst().orElseThrow();
        HouseId sacker = base.s.houses().stream().filter(h -> base.ruler(h.id()).isPresent())
                .map(House::id).filter(h -> !base.ix.realmHouse(hamlet.land()).equals(Optional.of(h))).findFirst()
                .orElseThrow();
        int turn = base.turn() - 8;
        long id = base.s.nextId();
        SiegeSettled sack = new SiegeSettled(new Head(id, turn, List.of(), hamlet.land(),
                List.of((long) sacker.v(), 0L, (long) gone.id().v()), 45, Optional.empty(), Optional.of(hamlet.id())),
                new WarId(-1), gone.id(), RealmEvent.Outcome.RAZED, 0, Optional.empty(), 3, 0, Optional.empty());
        SiteFell fell = new SiteFell(new Head(id + 1, turn, List.of(sack.cause()), hamlet.land(), List.of(), 0,
                Optional.empty(), Optional.of(hamlet.id())), hamlet.id(), Site.How.RAZED);
        RealmState st = base.s;
        List<Site> sites = st.sites().stream().map(x -> x.id().equals(hamlet.id())
                ? x.fallen(new Site.Fall(fell.cause(), Site.How.RAZED)) : x).toList();
        RealmState ruined = new RealmState(st.version(), st.turn(), (int) id + 2, st.holdings(), st.houses(),
                st.people(), st.lineages(), st.claims(), st.grudges(), st.wars(), st.pacts(), st.pending(),
                st.artifacts(), sites, st.beasts(), st.plots(), st.deJure());
        List<RealmEvent> history = new ArrayList<>(base.history());
        history.add(sack);
        history.add(fell);
        WorldView world = base.w.withTowns(base.w.towns().stream().filter(t -> !t.id().equals(gone.id())).toList(),
                base.w.ties());
        StoryWorld w = new StoryWorld(ruined, world, base.c, history);
        Director.Config cfg = Director.Config.defaults();
        Lead l = Hooks.find(w, cfg).stream().filter(x -> x.subject().equals("ruin:" + hamlet.id().v())).findFirst()
                .orElseThrow();
        assertEquals(Archetype.BOARD, l.archetype());
        assertEquals(Optional.of(Ref.of(hamlet.id())), l.role(Role.SITE));
        Ref.TownRef town = (Ref.TownRef) l.role(Role.TOWN).orElseThrow();
        int hops = w.ix.geo.hops(hamlet.land(), w.town(town.id()).orElseThrow().land());
        assertTrue(world.towns().stream().allMatch(t -> w.ix.geo.hops(hamlet.land(), t.land()) >= hops
                || w.ix.realmHouse(t.land()).flatMap(w::ruler).isEmpty()), "the nearest town with a lord");
        l.role(Role.TARGET).ifPresent(t -> assertEquals(Optional.of(sacker), w.houseOf(((Ref.PersonRef) t).id())));
        Questline q = Arcs.build(l, ArcShape.RESTORATION, w, cfg);
        assertEquals(List.of(), Checks.check(q, w), q.id());
        assertTrue(q.undertakings().stream().flatMap(u -> u.stages().stream()).flatMap(st2 -> st2.objectives().stream())
                .anyMatch(o -> o.verb() == Verb.REACH && o.target().equals(Ref.of(hamlet.id()))), "go to the ruin");
        System.out.println("== RUIN (made by hand) ==\n" + Outline.render(q, w));
    }

    @Test
    void aBountyIsForTheHouseTheBeastWrongedAndAimsAtTheLivingBeast() {
        Director.Config cfg = Director.Config.defaults();
        int bounties = 0;
        for (long seed : BOUNTY_SEEDS) {
            StoryWorld w = world(seed);
            for (Lead l : Hooks.find(w, cfg)) {
                if (l.archetype() != Archetype.BOUNTY) continue;
                bounties++;
                Ref.BeastRef b = (Ref.BeastRef) l.role(Role.BEAST).orElseThrow();
                var beast = w.beast(b.id()).orElseThrow();
                assertTrue(beast.alive(), "the beast still lives: " + l.subject());
                assertEquals(Optional.of(Ref.of(beast.lair())), l.role(Role.SITE), "its lair: " + l.subject());
                assertTrue(beast.wronged().contains(l.patronHouse(w)), "the wronged house asks: " + l.subject());
                Questline q = Arcs.build(l, Choices.seeded(seed).shape(l), w, cfg);
                assertTrue(q.endings().stream().anyMatch(e -> e.verb() == Verb.SLAY
                        && e.objectives().get(0).target().equals(b)), "slay it: " + q.id());
            }
        }
        assertTrue(bounties >= 1, "a beast still raids somewhere");
    }

    @Test
    void aBountyClosesWhenItsBeastIsSlainByAnotherHand() {
        Director.Config cfg = Director.Config.defaults();
        for (long seed : BOUNTY_SEEDS) {
            StoryWorld w = world(seed);
            Optional<Lead> bounty = Hooks.find(w, cfg).stream().filter(l -> l.archetype() == Archetype.BOUNTY)
                    .findFirst();
            if (bounty.isEmpty()) continue;
            Questline q = Arcs.build(bounty.get(), Choices.seeded(seed).shape(bounty.get()), w, cfg);
            assertEquals(Adapted.Fate.STANDS, Adapt.adapt(q, w).fate(), q.id());
            Ref.BeastRef b = (Ref.BeastRef) q.role(Role.BEAST).orElseThrow();
            RealmState st = w.s;
            Person hero = st.people().stream().filter(Person::alive).findFirst().orElseThrow();
            List<com.cybersicilian.exile.rules.realm.model.Beast> beasts = st.beasts().stream()
                    .map(x -> x.id().equals(b.id()) ? x.slainBy(hero.id(), new Cause(st.nextId(), w.turn())) : x)
                    .toList();
            RealmState after = new RealmState(st.version(), st.turn(), st.nextId() + 1, st.holdings(), st.houses(),
                    st.people(), st.lineages(), st.claims(), st.grudges(), st.wars(), st.pacts(), st.pending(),
                    st.artifacts(), st.sites(), beasts, st.plots(), st.deJure());
            Adapted a = Adapt.adapt(q, new StoryWorld(after, w.w, w.c, w.history()));
            assertEquals(Optional.of(Adapted.Closure.BEAST_SLAIN), a.closure(), q.id());
            return;
        }
        throw new AssertionError("no bounty in seeds 1-6");
    }

    @Test
    void theDirectorPlansWithPlacesAndRejectsNone() {
        int placed = 0;
        for (long seed : SEEDS) {
            StoryWorld w = world(seed);
            Director.Plan p = Director.plan(w, Director.Config.defaults(), Choices.seeded(seed));
            assertEquals(List.of(), p.rejected(), "seed " + seed);
            placed += (int) p.questlines().stream().filter(q -> q.role(Role.SITE).isPresent()).count();
        }
        assertTrue(placed >= 3, "planned questlines stand in places: " + placed);
    }
}

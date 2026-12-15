package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.realm.FeaturedFixture;
import com.cybersicilian.exile.rules.realm.RealmFixture;
import com.cybersicilian.exile.rules.realm.event.Cause;
import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.SiegeSettled;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.SiteFell;
import com.cybersicilian.exile.rules.realm.history.History;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.model.RealmState;
import com.cybersicilian.exile.rules.realm.model.Site;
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
 * plans with them and rejects none. Villages sacked by another people burn and are settled again (#1700), so ruins
 * within memory are board jobs for the nearest town.
 */
class StorySitesTest {
    private static final int YEARS = 300;
    private static final long[] SEEDS = {1, 2, 3};
    /**
     * A featured seed whose history ends with a beast awake and a house it wronged. Whether one lives at year 300 is
     * the seed's luck (#1697), and rarer luck since the demesne limit (#1562; Ian, 2026-12-14): a granted barony's
     * house is a family with an untitled adult to send, so most beasts are slain within a few years (4 of featured
     * seeds 1 to 90 end with one awake: 24, 42, 46 and 74; before the limit 3 of seeds 1 to 20).
     */
    static final long BEAST_SEED = 24;
    /** The seeds bounties are looked for in: the first six, then the one known to end with a beast awake. */
    private static final long[] BOUNTY_SEEDS = {1, 2, 3, 4, 5, 6, BEAST_SEED};
    /** The seeds every site kind is looked for in: a lair that still stands needs its beast alive. */
    static final long[] SITE_SEEDS = {1, 2, 3, BEAST_SEED};
    /** A ruin within memory is the seed's luck too (6 of featured seeds 1 to 16, #1730), so a board job is looked
     * for past seed 3, up to this one, until one is found. */
    private static final long LAST_RUIN_SEED = 16;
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
        for (long seed : SITE_SEEDS) {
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
        System.out.println("Site leads over seeds 1-3 and " + BEAST_SEED + ": " + counts);
        sample.forEach((k, v) -> System.out.println("== " + k + " ==\n" + v));
        for (String k : List.of("TOMB", "BATTLEFIELD", "VAULT", "LAIR", "RUIN")) {
            assertTrue(counts.getOrDefault(k, 0) > 0, "a questline at a " + k + ": " + counts);
        }
    }

    @Test
    void aRuinWithinMemoryIsABoardJobForTheNearestTown() {
        Director.Config cfg = Director.Config.defaults();
        int jobs = 0;
        for (long seed = 1; seed <= LAST_RUIN_SEED && (jobs == 0 || seed <= SEEDS.length); seed++) {
            StoryWorld w = world(seed);
            for (Lead l : Hooks.find(w, cfg)) {
                if (!l.subject().startsWith("ruin:")) continue;
                jobs++;
                assertEquals(Archetype.BOARD, l.archetype());
                Site ruin = w.site(((Ref.SiteRef) l.role(Role.SITE).orElseThrow()).id()).orElseThrow();
                assertTrue(ruin.settlement() && !ruin.standing(), "a fallen town: " + ruin);
                assertTrue(w.within(ruin.fell().get().by().turn(), cfg.memoryYears()), "within memory: " + ruin);
                Ref.TownRef town = (Ref.TownRef) l.role(Role.TOWN).orElseThrow();
                int hops = w.ix.geo.hops(ruin.land(), w.town(town.id()).orElseThrow().land());
                assertTrue(w.w.towns().stream().allMatch(t -> w.ix.geo.hops(ruin.land(), t.land()) >= hops
                        || w.ix.realmHouse(t.land()).flatMap(w::ruler).isEmpty()), "the nearest town with a lord");
                Optional<HouseId> sacker = w.event(ruin.fell().get().by().eventId(), SiteFell.class)
                        .flatMap(e -> w.event(e.head().causes().get(0).eventId()))
                        .filter(e -> e instanceof SiegeSettled).map(e -> new HouseId((int) (long) e.figures().get(0)));
                l.role(Role.TARGET).ifPresent(t -> assertEquals(sacker, w.houseOf(((Ref.PersonRef) t).id())));
                Questline q = Arcs.build(l, ArcShape.RESTORATION, w, cfg);
                assertEquals(List.of(), Checks.check(q, w), q.id());
                assertTrue(q.undertakings().stream().flatMap(u -> u.stages().stream())
                        .flatMap(st -> st.objectives().stream())
                        .anyMatch(o -> o.verb() == Verb.REACH && o.target().equals(Ref.of(ruin.id()))), "go to the ruin");
            }
        }
        assertTrue(jobs >= 1, "a town razed within memory in one of seeds 1 to " + LAST_RUIN_SEED + " (#1700)");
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
        throw new AssertionError("no bounty in seeds 1-6 or " + BEAST_SEED);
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

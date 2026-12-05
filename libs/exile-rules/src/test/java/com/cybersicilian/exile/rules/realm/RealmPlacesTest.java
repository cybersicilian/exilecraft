package com.cybersicilian.exile.rules.realm;

import com.cybersicilian.exile.rules.realm.calc.Settling;
import com.cybersicilian.exile.rules.realm.event.Apply;
import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.Death;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.HamletFounded;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.PersonDied;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.SiegeSettled;
import com.cybersicilian.exile.rules.realm.history.Annals;
import com.cybersicilian.exile.rules.realm.history.History;
import com.cybersicilian.exile.rules.realm.history.Shocks;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.RealmState;
import com.cybersicilian.exile.rules.realm.people.Culture;
import com.cybersicilian.exile.rules.realm.world.Feature;
import com.cybersicilian.exile.rules.realm.world.Feature.Kind;
import com.cybersicilian.exile.rules.realm.world.Land;
import com.cybersicilian.exile.rules.realm.world.Shock;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Lore from places (#1632, docs/lore-generation.md rule 1): over a map with rivers, passes, ore, coasts, marsh and a
 * crater, houses seat where their people want to live, hamlets are founded at their features, wars are fought at the
 * crossings, floods and fevers start in the wet, and the Starfall strikes its crater. Same seed, same history.
 */
class RealmPlacesTest {
    private static final int YEARS = 300;

    record Run(RealmFixture.Setup f, List<RealmEvent> events, List<Shock> shocks) {
        <E extends RealmEvent> List<E> all(Class<E> k) {
            return events.stream().filter(k::isInstance).map(k::cast).toList();
        }
    }

    private static final Map<Long, Run> RUNS = new HashMap<>();

    static synchronized Run cached(long seed) {
        return RUNS.computeIfAbsent(seed, s -> run(s, false));
    }

    static Run run(long seed, boolean checkEveryTurn) {
        RealmFixture.Setup f = FeaturedFixture.setup(seed, 40);
        Invariants inv = new Invariants();
        List<RealmEvent> events = new ArrayList<>();
        List<Shock> shocks = new ArrayList<>();
        RealmState[] prev = {f.genesis()};
        History.run(f.genesis(), f.world(), f.config(), YEARS, (r, w) -> {
            events.addAll(r.events());
            shocks.addAll(w.shocks());
            if (checkEveryTurn) {
                assertEquals(r.next(), Apply.fold(prev[0], r.events()), "fold == next at turn " + r.baseTurn());
                inv.check(r.next(), r.events(), f.config());
                inv.season(w, r.events(), r.baseTurn());
            }
            prev[0] = r.next();
        });
        return new Run(f, events, shocks);
    }

    private static Land land(RealmFixture.Setup f, LandId id) {
        return f.lands().stream().filter(l -> l.id().equals(id)).findFirst().orElseThrow();
    }

    @Test
    void featuredHistoryIsLawfulEveryTurn() {
        for (long seed : new long[]{1, 2}) run(seed, true);
    }

    @Test
    void sameSeedSameHistory() {
        assertEquals(run(3, false).events(), run(3, false).events());
    }

    @Test
    void seatsStandWhereTheirPeopleWantToLive() {
        int seats = 0;
        int wanted = 0;
        for (long seed = 1; seed <= 6; seed++) {
            RealmFixture.Setup f = cached(seed).f();
            for (Holding h : f.genesis().holdings()) {
                Culture cu = f.config().culture(h.culture());
                Land seat = land(f, h.lands().get(0));
                Optional<Feature> at = Settling.bestSlot(cu, seat).flatMap(s -> s.feature().map(seat::feature));
                seats++;
                if (at.isPresent() && cu.wants(at.get().kind()) > 0) wanted++;
                if (seed == 1) {
                    System.out.println("seat, seed 1: " + cu.id().v() + " at " + seat.name()
                            + at.map(x -> ", on " + FeaturedFixture.words(x)).orElse(", on open ground"));
                }
            }
        }
        System.out.println("seats on a wanted feature: " + wanted + " of " + seats);
        assertTrue(wanted * 4 >= seats * 3, "three in four seats on a feature their people want: " + wanted + "/" + seats);
    }

    /** The best site is the most wanted feature on offer, then a preferred land kind, then the lower land id. */
    @Test
    void theBestSiteIsTheMostWantedFeature() {
        TurnConfig c = RealmFixture.config(1);
        Culture settler = c.culture(RealmFixture.SETTLER);
        Culture artificer = c.culture(RealmFixture.ARTIFICER);
        List<Feature> fs = List.of(new Feature(Kind.ORE, "", "silver", 0, 0), new Feature(Kind.FORD, "Ash Ford", "", 9, 0));
        Land mixed = new Land(new LandId(2), "r2", "Ashmoor", 1, "ridge", 30, List.of(), List.of(
                new Land.SiteSlot(0, "ridge"), new Land.SiteSlot(1, "ridge", Optional.of(0)),
                new Land.SiteSlot(2, "ridge", Optional.of(1))), fs);
        Land open = new Land(new LandId(1), "r1", "Openfield", 1, "plain", 30, List.of(), List.of(new Land.SiteSlot(0, "plain")),
                List.of());
        assertEquals(2, Settling.bestSlot(settler, mixed).orElseThrow().index(), "Settlers take the ford");
        assertEquals(1, Settling.bestSlot(artificer, mixed).orElseThrow().index(), "Artificers take the ore");
        assertEquals(mixed, Settling.best(settler, List.of(open, mixed)).orElseThrow().land(), "a ford beats a preferred plain");
        assertEquals(mixed, Settling.best(c.culture(RealmFixture.HOLLOWED), List.of(mixed, open)).orElseThrow().land(),
                "with no wanted feature, a preferred land kind (the Hollowed keep to the ridges)");
        assertEquals(open, Settling.best(c.culture(RealmFixture.GLEANING), List.of(mixed, open)).orElseThrow().land(),
                "with nothing wanted or preferred, the lower land id");
    }

    @Test
    void hamletsAreFoundedAtTheirFeatures() {
        int hamlets = 0;
        int placed = 0;
        int mines = 0;
        for (long seed = 1; seed <= 6; seed++) {
            Run r = cached(seed);
            for (HamletFounded h : r.all(HamletFounded.class)) {
                Land l = land(r.f(), h.land());
                Land.SiteSlot slot = l.freeSites().get(h.site());
                assertEquals(slot.feature(), h.head().feature(), "a founding is placed at its site's feature");
                hamlets++;
                if (slot.feature().isPresent()) placed++;
                if (slot.feature().map(l::feature).filter(x -> x.is(Kind.ORE)).isPresent()) mines++;
            }
        }
        System.out.println("hamlets: " + hamlets + ", at a feature " + placed + ", on ore " + mines);
        assertTrue(hamlets >= 6, "hamlets are founded: " + hamlets);
        // The old rule put every hamlet on a land's first (open) site; now a wanted feature wins wherever one is
        // on offer, and the rest of the neighbouring land is open ground or features the people does not want.
        assertTrue(placed * 3 >= hamlets, "a third or more at a feature: " + placed + "/" + hamlets);
        assertTrue(mines >= 1, "a mining hamlet on an ore body");
    }

    @Test
    void warsAreFoughtAtTheCrossings() {
        int sieges = 0;
        int atCrossing = 0;
        Map<Kind, Integer> kinds = new TreeMap<>();
        for (long seed = 1; seed <= 6; seed++) {
            Run r = cached(seed);
            for (SiegeSettled s : r.all(SiegeSettled.class)) {
                sieges++;
                if (s.head().feature().isEmpty()) continue;
                Land l = land(r.f(), s.head().where());
                int f = s.head().feature().get();
                assertTrue(l.links().stream().anyMatch(k -> k.feature().equals(Optional.of(f))
                        && k.crossing() != Land.Crossing.OPEN), "a siege is placed only at a crossing");
                atCrossing++;
                kinds.merge(l.feature(f).kind(), 1, Integer::sum);
            }
        }
        System.out.println("sieges: " + sieges + ", at a crossing " + atCrossing + " " + kinds);
        assertTrue(kinds.getOrDefault(Kind.PASS, 0) + kinds.getOrDefault(Kind.FORD, 0) >= 1, "fought at a pass or ford");
    }

    @Test
    void floodsAndFeversStartInTheWet() {
        int floods = 0;
        for (long seed = 1; seed <= 4; seed++) {
            Run r = cached(seed);
            for (Shock s : r.shocks()) {
                if (s.kind() == Shock.Kind.FLOOD) {
                    floods++;
                    s.lands().forEach(l -> assertTrue(land(r.f(), l).has(Kind.FLOODPLAIN), "floods only floodplains"));
                }
                if (s.kind() == Shock.Kind.PLAGUE) {
                    Land origin = land(r.f(), s.lands().get(0));
                    assertTrue(origin.has(Kind.MARSH) || origin.has(Kind.FLOODPLAIN), "a fever starts in the wet");
                }
            }
            for (PersonDied d : r.all(PersonDied.class)) {
                if (d.death() == Death.FLOOD) assertTrue(land(r.f(), d.head().where()).has(Kind.FLOODPLAIN));
            }
        }
        assertTrue(floods >= 4, "rivers flood: " + floods);
    }

    @Test
    void theStarfallStrikesItsCrater() {
        RealmFixture.Setup f = FeaturedFixture.setup(1, 40);
        List<LandId> craters = f.lands().stream().filter(l -> l.has(Kind.CRATER)).map(Land::id).toList();
        assertEquals(1, craters.size());
        assertEquals(craters, Shocks.starfall(f.lands(), 300).lands());
        RealmFixture.Setup plain = RealmFixture.setup(1, 40);
        assertTrue(Shocks.starfall(plain.lands(), 300).lands().stream().allMatch(l -> land(plain, l).ring() == 0));
    }

    /** The chronicle with its places: every placed line says where in the land it happened. */
    @Test
    void aHistoryOfPlaces() {
        Run r = cached(7);
        Annals annals = new Annals(r.f().genesis(), r.f().lands(), r.f().config(), -300);
        int placed = 0;
        System.out.println("=== Seed 7, the events that happened at a place ===");
        for (RealmEvent e : r.events()) {
            Optional<String> line = annals.line(e);
            if (line.isEmpty() || e.head().feature().isEmpty()) continue;
            Feature f = land(r.f(), e.head().where()).feature(e.head().feature().get());
            System.out.println(line.get() + "  @ " + FeaturedFixture.words(f));
            placed++;
        }
        System.out.println("=== " + placed + " placed lines ===");
        assertTrue(placed >= 5, "a history with places in it");
    }
}

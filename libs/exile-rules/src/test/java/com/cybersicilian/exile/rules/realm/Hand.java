package com.cybersicilian.exile.rules.realm;

import com.cybersicilian.exile.rules.realm.calc.Geo;
import com.cybersicilian.exile.rules.realm.calc.Index;
import com.cybersicilian.exile.rules.realm.model.*;
import com.cybersicilian.exile.rules.realm.model.Ids.*;
import com.cybersicilian.exile.rules.realm.people.TraitTag;
import com.cybersicilian.exile.rules.realm.world.*;

import java.util.*;

/** A hand-built realm for step tests: a line of lands, houses, people, holdings and towns, at turn 400. */
final class Hand {
    static final int TURN = 400;
    final TurnConfig config;
    final List<Land> lands = new ArrayList<>();
    final List<House> houses = new ArrayList<>();
    final List<Person> people = new ArrayList<>();
    final List<Holding> holdings = new ArrayList<>();
    final List<TownView> towns = new ArrayList<>();
    final List<TieView> ties = new ArrayList<>();
    final List<Pact> pacts = new ArrayList<>();
    final List<Claim> claims = new ArrayList<>();
    final List<Grudge> grudges = new ArrayList<>();
    final List<War> wars = new ArrayList<>();
    final List<Site> sites = new ArrayList<>();
    private int next = 1000;

    Hand(TurnConfig config, int landCount) {
        this.config = config;
        for (int i = 0; i < landCount; i++) {
            List<LandId> nb = new ArrayList<>();
            if (i > 0) nb.add(new LandId(i - 1));
            if (i < landCount - 1) nb.add(new LandId(i + 1));
            lands.add(new Land(new LandId(i), "region_" + i, "Testmoor " + i, 1, "plain", 40, nb, List.of()));
        }
    }

    HouseId house(CultureId culture) {
        HouseId id = new HouseId(next++);
        houses.add(new House(id, culture, "house.Test" + id.v(), 1, false, 0, 0));
        return id;
    }

    Person person(HouseId house, int bornTurn, Person.Sex sex, Person mother, Person father, TraitTag... traits) {
        PersonId id = new PersonId(next++);
        Person p = new Person(id, house, "Test" + id.v(), 1, bornTurn, 0, sex,
                Optional.ofNullable(mother).map(Person::id), Optional.ofNullable(father).map(Person::id),
                Optional.empty(), traits.length == 0 ? Set.of() : EnumSet.copyOf(Arrays.asList(traits)), List.of(),
                Optional.empty());
        people.add(p);
        return p;
    }

    Person adult(HouseId house, TraitTag... traits) {
        return person(house, TURN - 160, Person.Sex.MALE, null, null, traits);
    }

    void dies(Person p) {
        people.replaceAll(x -> x.id().equals(p.id()) ? x.died(TURN - 1) : x);
    }

    void marry(Person a, Person b) {
        people.replaceAll(x -> x.id().equals(a.id()) ? x.married(b.id()) : x.id().equals(b.id()) ? x.married(a.id()) : x);
    }

    Holding barony(int land, Person holder, Holding liege, int opinion, int rate) {
        CultureId c = houses.stream().filter(h -> h.id().equals(holder.house())).findFirst().orElseThrow().culture();
        Holding h = new Holding(new HoldingId(next++), Rank.BARONY, List.of(new LandId(land)),
                Optional.ofNullable(liege).map(Holding::id), Optional.of(holder.id()), c, opinion, 0, rate, 100,
                false, 0);
        holdings.add(h);
        return h;
    }

    Holding duchy(Person holder) {
        CultureId c = houses.stream().filter(h -> h.id().equals(holder.house())).findFirst().orElseThrow().culture();
        Holding h = new Holding(new HoldingId(next++), Rank.DUCHY, List.of(), Optional.empty(),
                Optional.of(holder.id()), c, 0, 0, 0, 100, false, 0);
        holdings.add(h);
        return h;
    }

    /** A town whose levy is exactly {@code guards} fighters (no people, full mood). */
    TownView town(int land, int guards) {
        TownView t = new TownView(new TownId(towns.size() + 1), new LandId(land), TownRank.VILLAGE, 0, 10_000, 1_000,
                1000, 1000, guards, 0, 10, false, false);
        towns.add(t);
        return t;
    }

    RealmState state() {
        Comparator<Person> byId = Comparator.comparing(Person::id);
        return new RealmState(RealmVersion.CURRENT, TURN, next, holdings.stream().sorted(Comparator.comparing(
                Holding::id)).toList(), houses, people.stream().sorted(byId).toList(), List.of(),
                claims.stream().sorted(Claim.ORDER).toList(), grudges, wars, pacts.stream().sorted(Pact.ORDER).toList(), List.of(), List.of(), sites, List.of(), List.of(),
                new DeJure(new TreeMap<>(), new TreeMap<>()));
    }

    WorldView world() {
        return new WorldView(lands, towns, ties, List.of(), List.of(), List.of());
    }

    Index index() {
        return new Index(state(), world(), Geo.of(lands), config);
    }

    int nextId() {
        return next++;
    }
}

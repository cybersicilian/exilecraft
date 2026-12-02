package com.cybersicilian.exile.rules.realm.history;

import com.cybersicilian.exile.rules.realm.RealmVersion;
import com.cybersicilian.exile.rules.realm.TurnConfig;
import com.cybersicilian.exile.rules.realm.calc.Dice;
import com.cybersicilian.exile.rules.realm.calc.Geo;
import com.cybersicilian.exile.rules.realm.calc.Settling;
import com.cybersicilian.exile.rules.realm.event.Cause;
import com.cybersicilian.exile.rules.realm.model.*;
import com.cybersicilian.exile.rules.realm.model.Ids.*;
import com.cybersicilian.exile.rules.realm.people.Culture;
import com.cybersicilian.exile.rules.realm.people.TraitTag;
import com.cybersicilian.exile.rules.realm.world.Feature;
import com.cybersicilian.exile.rules.realm.world.Land;
import com.cybersicilian.exile.rules.realm.world.TieView;
import com.cybersicilian.exile.rules.realm.world.TownView;
import com.cybersicilian.exile.rules.realm.world.WorldView;

import java.util.*;

/**
 * The first page of history: the fixed de jure map, then founding houses (no two of one name), each a named ruling
 * couple with a few named children holding one barony (landless peoples get a small order and no land), and the
 * towns on their seats. {@link #seats} chooses those seats by what each people wants of the land. The first sites
 * stand where the history starts: each seat at the slot its people like best (and a mine when that is an ore body),
 * and each order's house at the best site left for it.
 */
public final class Genesis {
    private static final int STEP = 97;

    private Genesis() {
    }

    /** A founding house: its people and its seat. Landless peoples ignore the seat. */
    public record Founder(CultureId culture, LandId seat) {
    }

    /**
     * How many founding houses a people gets, and its homeland (the lands its houses may seat on; empty for
     * anywhere). Landless peoples are listed with no seat.
     */
    public record Quota(CultureId people, int houses, Set<LandId> homeland) {
        public Quota {
            homeland = Set.copyOf(homeland);
        }
    }

    /**
     * Founding seats: the peoples take turns (in quota order), each house choosing the most appealing free site in its
     * homeland at least {@code gap} hops from every seat already chosen. The gap narrows by one when no land is left,
     * so every house is seated if the map has room. Landless peoples get {@link LandId#NONE}.
     */
    public static List<Founder> seats(List<Land> lands, List<Quota> quotas, TurnConfig c, int gap) {
        Geo geo = Geo.of(lands);
        List<Founder> out = new ArrayList<>();
        List<LandId> taken = new ArrayList<>();
        int[] left = quotas.stream().mapToInt(Quota::houses).toArray();
        boolean any = true;
        while (any) {
            any = false;
            for (int q = 0; q < quotas.size(); q++) {
                if (left[q] <= 0) continue;
                any = true;
                left[q]--;
                Quota quota = quotas.get(q);
                Culture cu = c.culture(quota.people());
                if (!cu.landed()) {
                    out.add(new Founder(cu.id(), LandId.NONE));
                    continue;
                }
                for (int g = gap; g >= 1; g--) {
                    int min = g;
                    List<Land> open = lands.stream()
                            .filter(l -> quota.homeland().isEmpty() || quota.homeland().contains(l.id()))
                            .filter(l -> taken.stream().allMatch(t -> geo.hops(t, l.id()) >= min))
                            .toList();
                    Optional<Settling.Site> site = Settling.best(cu, open);
                    if (site.isPresent()) {
                        taken.add(site.get().land().id());
                        out.add(new Founder(cu.id(), site.get().land().id()));
                        break;
                    }
                }
            }
        }
        return out;
    }

    public static RealmState build(List<Land> lands, List<Founder> founders, TurnConfig c) {
        long seed = c.seed();
        int[] next = {1};
        DeJure dj = DeJureMap.build(lands, seed, next);
        List<Holding> holdings = new ArrayList<>();
        List<House> houses = new ArrayList<>();
        List<Person> people = new ArrayList<>();
        Set<String> used = new HashSet<>();
        List<HouseId> ids = new ArrayList<>();
        for (Founder f : founders) {
            Culture cu = c.culture(f.culture());
            HouseId hid = new HouseId(next[0]++);
            ids.add(hid);
            int pick = Dice.pick(seed, 0, STEP, hid.v(), 1, Math.max(1, cu.names().houses().size()));
            String key = cu.names().houseKey(pick, used);
            used.add(key);
            houses.add(new House(hid, cu.id(), key, Dice.hash(seed, hid.v(), 0, STEP), false, 0, 0));
            Set<String> names = new HashSet<>();
            if (!cu.landed()) {
                for (int i = 0; i < 3; i++) people.add(person(next, hid, -100 - 8 * i, i % 2 == 0, cu, seed, names));
                continue;
            }
            int age = 100 + Dice.pick(seed, 0, STEP, hid.v(), 2, 80);
            Person ruler = person(next, hid, -age, Dice.roll(seed, 0, STEP, hid.v(), 3) < 0.5, cu, seed, names);
            Person spouse = person(next, hid, -age + 8, ruler.sex() == Person.Sex.FEMALE, cu, seed, names);
            ruler = ruler.married(spouse.id());
            spouse = spouse.married(ruler.id());
            people.add(ruler);
            people.add(spouse);
            Person mother = ruler.sex() == Person.Sex.FEMALE ? ruler : spouse;
            Person father = mother == ruler ? spouse : ruler;
            int kids = 1 + Dice.pick(seed, 0, STEP, hid.v(), 4, 3);
            for (int k = 0; k < kids; k++) {
                Person child = person(next, hid, -Math.max(4, age - 80 - 12 * k), Dice.roll(seed, k, STEP, hid.v(), 5) < 0.5,
                        cu, seed, names);
                people.add(new Person(child.id(), hid, child.given(), 1, child.bornTurn(), 0, child.sex(),
                        Optional.of(mother.id()), Optional.of(father.id()), Optional.empty(), child.traits(), List.of(),
                        Optional.empty()));
            }
            holdings.add(new Holding(new HoldingId(next[0]++), Rank.BARONY, List.of(f.seat()), Optional.empty(),
                    Optional.of(ruler.id()), cu.id(), 0, 0, 0, 100, false, 0));
        }
        List<Site> sites = sites(lands, founders, ids, c, next);
        return new RealmState(RealmVersion.CURRENT, 0, next[0], holdings, houses, people, List.of(), List.of(),
                List.of(), List.of(), List.of(), List.of(), List.of(), sites, List.of(), List.of(), dj).checkSorted();
    }

    /** The sites standing at genesis: seats (and their mines), then the orders' houses on lands no seat took. */
    private static List<Site> sites(List<Land> lands, List<Founder> founders, List<HouseId> ids, TurnConfig c,
                                    int[] next) {
        Geo geo = Geo.of(lands);
        List<Site> out = new ArrayList<>();
        Set<LandId> seated = new HashSet<>();
        for (int i = 0; i < founders.size(); i++) {
            Founder f = founders.get(i);
            Culture cu = c.culture(f.culture());
            if (!cu.landed() || f.seat().equals(LandId.NONE)) continue;
            seated.add(f.seat());
            Land land = geo.land(f.seat());
            Optional<Land.SiteSlot> slot = Settling.bestSlot(cu, land);
            Optional<Integer> feature = slot.flatMap(Land.SiteSlot::feature);
            Optional<HouseId> house = Optional.of(ids.get(i));
            out.add(new Site.Plan(Site.Kind.SEAT, land.id(), slot.map(Land.SiteSlot::index), feature, cu.id(), house)
                    .make(new SiteId(next[0]++), Cause.GENESIS));
            if (feature.map(x -> land.feature(x).is(Feature.Kind.ORE)).orElse(false)) {
                out.add(new Site.Plan(Site.Kind.MINE, land.id(), Optional.empty(), feature, cu.id(), house)
                        .make(new SiteId(next[0]++), Cause.GENESIS));
            }
        }
        for (int i = 0; i < founders.size(); i++) {
            Culture cu = c.culture(founders.get(i).culture());
            if (cu.landed()) continue;
            List<Land> open = lands.stream().filter(l -> !seated.contains(l.id())).toList();
            Optional<Settling.Site> best = Settling.best(cu, open);
            if (best.isEmpty()) continue;
            seated.add(best.get().land().id());
            out.add(new Site.Plan(Site.Kind.ORDER_HOUSE, best.get().land().id(), Optional.of(best.get().slot().index()),
                    best.get().slot().feature(), cu.id(), Optional.of(ids.get(i))).make(new SiteId(next[0]++), Cause.GENESIS));
        }
        return out;
    }

    /** A founding member, named apart from the rest of the house ({@code names} so far). */
    private static Person person(int[] next, HouseId house, int born, boolean female, Culture cu, long seed,
                                 Set<String> names) {
        PersonId id = new PersonId(next[0]++);
        Set<TraitTag> traits = EnumSet.noneOf(TraitTag.class);
        int total = cu.rulerTraitWeights().values().stream().mapToInt(Integer::intValue).sum();
        for (int salt = 0; salt < 2 && total > 0; salt++) {
            int r = Dice.pick(seed, 0, STEP, id.v(), 10 + salt, total);
            for (var e : cu.rulerTraitWeights().entrySet()) {
                r -= e.getValue();
                if (r < 0) {
                    traits.add(e.getKey());
                    break;
                }
            }
        }
        String given = cu.names().givenFree(Dice.pick(seed, 0, STEP, id.v(), 12,
                Math.max(1, cu.names().given().size())), names, Set.of());
        names.add(given);
        return new Person(id, house, given, 1, born, 0, female ? Person.Sex.FEMALE : Person.Sex.MALE, Optional.empty(),
                Optional.empty(), Optional.empty(), traits, List.of(), Optional.empty());
    }

    /** The world at genesis: a town on each held seat at half its land's capacity, and seeded ties. */
    public static WorldView world(List<Land> lands, RealmState s, TurnConfig c) {
        Geo geo = Geo.of(lands);
        List<TownView> towns = new ArrayList<>();
        int id = 1;
        for (Holding h : s.holdings()) {
            for (LandId l : h.lands()) {
                int pop = Math.max(4, geo.land(l).capacity() / 2);
                towns.add(SyntheticTowns.town(new TownId(id++), l, pop, 2_000L * pop, 950, false, false));
            }
        }
        WorldView w = new WorldView(lands, towns, List.of(), List.of(), List.of(), List.of());
        List<TieView> ties = SyntheticTowns.ties(w, s, towns, c, geo, c.seed(), -1);
        return w.withTowns(towns, ties);
    }
}

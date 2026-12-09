package com.cybersicilian.exile.rules.realm.calc;

import com.cybersicilian.exile.rules.realm.TurnConfig;
import com.cybersicilian.exile.rules.realm.history.Lineage;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.House;
import com.cybersicilian.exile.rules.realm.model.Ids.CultureId;
import com.cybersicilian.exile.rules.realm.model.Ids.HoldingId;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.model.RealmState;
import com.cybersicilian.exile.rules.realm.model.Seat;
import com.cybersicilian.exile.rules.realm.people.Culture;
import com.cybersicilian.exile.rules.realm.world.TownView;
import com.cybersicilian.exile.rules.realm.world.WorldView;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Read-only lookups over one frozen state and world: who holds what, who is whose vassal and child, which towns lie
 * where, and realm power (memoised; it stores nothing between steps). Every list it returns is in id order.
 */
public final class Index {
    public final RealmState s;
    public final WorldView w;
    public final Geo geo;
    public final TurnConfig c;
    private final Map<Integer, Holding> holdings = new HashMap<>();
    private final Map<Integer, Person> people = new HashMap<>();
    private final Map<Integer, House> houses = new HashMap<>();
    private final Map<Integer, List<Holding>> vassals = new HashMap<>();
    private final Map<Integer, List<Holding>> heldBy = new HashMap<>();
    private final Map<Integer, Holding> barony = new HashMap<>();
    private final Map<Integer, List<Person>> children = new HashMap<>();
    private final Map<Integer, List<TownView>> towns = new HashMap<>();
    private final Map<Integer, List<Person>> members = new HashMap<>();
    private final Set<Integer> seated = new HashSet<>();
    private final Map<Integer, Long> power = new HashMap<>();
    private final Map<Integer, Long> own = new HashMap<>();
    private final Map<Integer, List<LandId>> lands = new HashMap<>();
    private final Map<Integer, LandId> seats = new HashMap<>();
    private final Map<Integer, Optional<HouseId>> realmHouse = new HashMap<>();
    private List<Holding> tops;
    private Map<Integer, List<Holding>> realms;
    private Relations relations;
    private Sites sites;
    private Map<Integer, Lineage> folded;

    public Index(RealmState s, WorldView w, Geo geo, TurnConfig c) {
        this.s = s;
        this.w = w;
        this.geo = geo;
        this.c = c;
        for (Holding h : s.holdings()) {
            holdings.put(h.id().v(), h);
            h.liege().ifPresent(l -> vassals.computeIfAbsent(l.v(), k -> new ArrayList<>()).add(h));
            h.holder().ifPresent(p -> heldBy.computeIfAbsent(p.v(), k -> new ArrayList<>()).add(h));
            for (LandId l : h.lands()) barony.put(l.v(), h);
        }
        for (House h : s.houses()) houses.put(h.id().v(), h);
        for (Person p : s.people()) {
            people.put(p.id().v(), p);
            if (p.alive()) members.computeIfAbsent(p.house().v(), k -> new ArrayList<>()).add(p);
            p.mother().ifPresent(m -> children.computeIfAbsent(m.v(), k -> new ArrayList<>()).add(p));
            p.father().ifPresent(f -> children.computeIfAbsent(f.v(), k -> new ArrayList<>()).add(p));
        }
        Comparator<Person> eldest = Comparator.comparingInt(Person::bornTurn).thenComparing(Person::id);
        children.values().forEach(l -> l.sort(eldest));
        for (TownView t : w.towns()) towns.computeIfAbsent(t.land().v(), k -> new ArrayList<>()).add(t);
        for (Seat x : s.seats()) seated.add(x.person().v());
    }

    /** Whether a player's character stands for this person (docs/plans/ck3-layer.md). */
    public boolean seated(PersonId p) { return seated.contains(p.v()); }

    public Relations rel() {
        if (relations == null) relations = new Relations(this);
        return relations;
    }

    public Sites sites() {
        if (sites == null) sites = new Sites(s.sites());
        return sites;
    }

    // Plain lookups.
    public int turn() { return s.turn(); }
    public Holding holding(HoldingId id) { return holdings.get(id.v()); }
    /** A living or recently dead person; null once folded into the lineage. */
    public Person person(PersonId id) { return people.get(id.v()); }
    public House house(HouseId id) { return houses.get(id.v()); }
    public Culture culture(CultureId id) { return c.culture(id); }
    public Culture cultureOf(HouseId h) { return c.culture(house(h).culture()); }
    public List<Holding> vassals(Holding h) { return vassals.getOrDefault(h.id().v(), List.of()); }
    public List<Holding> heldBy(PersonId p) { return heldBy.getOrDefault(p.v(), List.of()); }
    public Optional<Holding> barony(LandId land) { return Optional.ofNullable(barony.get(land.v())); }
    public List<Person> children(PersonId p) { return children.getOrDefault(p.v(), List.of()); }
    public List<TownView> towns(LandId land) { return towns.getOrDefault(land.v(), List.of()); }

    public Optional<HouseId> houseOf(Holding h) {
        return h.holder().map(this::person).map(Person::house);
    }

    public Holding top(Holding h) {
        Holding x = h;
        while (x.liege().isPresent()) x = holding(x.liege().get());
        return x;
    }

    /** Independent holdings, in id order. */
    public List<Holding> tops() {
        if (tops == null) tops = s.holdings().stream().filter(h -> h.liege().isEmpty()).toList();
        return tops;
    }

    /** A house's independent holdings, highest rank first, then by id. */
    public List<Holding> realms(HouseId house) {
        if (realms == null) {
            realms = new HashMap<>();
            for (Holding t : tops()) {
                houseOf(t).ifPresent(h -> realms.computeIfAbsent(h.v(), k -> new ArrayList<>()).add(t));
            }
            realms.values().forEach(l -> l.sort(Comparator.comparing(Holding::rank).reversed()
                    .thenComparing(Holding::id)));
        }
        return realms.getOrDefault(house.v(), List.of());
    }

    public Optional<Holding> realm(HouseId house) {
        List<Holding> r = realms(house);
        return r.isEmpty() ? Optional.empty() : Optional.of(r.get(0));
    }

    /** The house whose realm this land lies in. */
    public Optional<HouseId> realmHouse(LandId land) {
        Optional<HouseId> m = realmHouse.get(land.v());
        if (m == null) {
            m = barony(land).map(this::top).flatMap(this::houseOf);
            realmHouse.put(land.v(), m);
        }
        return m;
    }

    /** Every land under a holding, sorted. */
    public List<LandId> lands(Holding h) {
        List<LandId> m = lands.get(h.id().v());
        if (m != null) return m;
        List<LandId> out = new ArrayList<>(h.lands());
        for (Holding v : vassals(h)) out.addAll(lands(v));
        out.sort(null);
        lands.put(h.id().v(), out);
        return out;
    }

    public List<TownView> townsUnder(Holding h) {
        List<TownView> out = new ArrayList<>();
        for (LandId l : lands(h)) out.addAll(towns(l));
        return out;
    }

    /** The seat: the most peopled land among those its holder holds directly, else among all its lands. */
    public LandId seat(Holding h) {
        if (!h.lands().isEmpty()) return h.lands().get(0);
        LandId m = seats.get(h.id().v());
        if (m == null) {
            m = findSeat(h);
            seats.put(h.id().v(), m);
        }
        return m;
    }

    private LandId findSeat(Holding h) {
        LandId best = LandId.NONE;
        int bestPop = -1;
        boolean bestOwn = false;
        for (LandId l : lands(h)) {
            boolean ownLand = barony(l).flatMap(Holding::holder).equals(h.holder());
            int pop = towns(l).stream().mapToInt(TownView::population).sum();
            if ((ownLand && !bestOwn) || (ownLand == bestOwn && pop > bestPop)) {
                best = l;
                bestPop = pop;
                bestOwn = ownLand;
            }
        }
        return best;
    }

    public Optional<TownView> seatTown(Holding h) {
        return towns(seat(h)).stream().max(Comparator.comparingInt(TownView::population)
                .thenComparing(TownView::id, Comparator.reverseOrder()));
    }

    /**
     * P_r = Σ own towns' levy + Σ vassals λ·e(h)·P_v. A title its holder also holds is loyal (λ = 1) but still far
     * (e(h) applies), so a sprawling demesne weakens with distance like any realm.
     */
    public long power(Holding h) {
        Long m = power.get(h.id().v());
        if (m != null) return m;
        long p = 0;
        Culture cu = culture(h.culture());
        for (LandId l : h.lands()) for (TownView t : towns(l)) p += Power.levy(t, cu);
        LandId seat = seat(h);
        for (Holding v : vassals(h)) {
            int opinion = v.holder().equals(h.holder()) ? 100 : v.opinion();
            p += Power.vassalShare(power(v), opinion, geo.hops(seat, seat(v)));
        }
        power.put(h.id().v(), p);
        return p;
    }

    /** P_own: the towns its holder holds directly, down the demesne. */
    public long own(Holding h) {
        Long m = own.get(h.id().v());
        if (m != null) return m;
        long p = 0;
        Culture cu = culture(h.culture());
        for (LandId l : h.lands()) for (TownView t : towns(l)) p += Power.levy(t, cu);
        for (Holding v : vassals(h)) if (v.holder().equals(h.holder())) p += own(v);
        own.put(h.id().v(), p);
        return p;
    }

    /** Full levy of every town under a holding (no loyalty discount): what a war starts with. */
    public long levy(Holding h) {
        long p = 0;
        for (LandId l : lands(h)) {
            Culture cu = culture(barony(l).map(Holding::culture).orElse(h.culture()));
            for (TownView t : towns(l)) p += Power.levy(t, cu);
        }
        return p;
    }

    public List<Person> members(HouseId h) { return members.getOrDefault(h.v(), List.of()); }

    /** A person's known parents, living, dead or folded into the lineage (which keeps one). */
    public List<PersonId> parents(PersonId id) {
        Person p = person(id);
        if (p != null) return Stream.of(p.father(), p.mother()).flatMap(Optional::stream).toList();
        if (folded == null) {
            folded = new HashMap<>();
            for (Lineage l : s.lineages()) folded.put(l.id().v(), l);
        }
        Lineage l = folded.get(id.v());
        return l == null ? List.of() : l.parent().stream().toList();
    }

    /**
     * Too close to wed: the same house, parent and child, grandparent and grandchild, or children of a shared parent.
     */
    public boolean closeKin(Person a, Person b) {
        if (a.house().equals(b.house())) return true;
        List<PersonId> pa = parents(a.id());
        List<PersonId> pb = parents(b.id());
        if (pa.contains(b.id()) || pb.contains(a.id()) || pa.stream().anyMatch(pb::contains)) return true;
        return pa.stream().anyMatch(p -> parents(p).contains(b.id())) || pb.stream().anyMatch(p -> parents(p)
                .contains(a.id()));
    }

    public boolean adult(Person p) { return p.age(turn()) >= c.tuning().adultTurns(); }

    /** The house's ruler: the holder of its realm, else its eldest living adult. */
    public Optional<Person> ruler(HouseId h) {
        Optional<Person> r = realm(h).flatMap(Holding::holder).map(this::person);
        if (r.isPresent()) return r;
        return members(h).stream().filter(this::adult).min(Comparator.comparingInt(Person::bornTurn)
                .thenComparing(Person::id));
    }
}

package com.cybersicilian.exile.rules.realm.step;

import com.cybersicilian.exile.rules.realm.calc.Index;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.people.SuccessionLaw;
import com.cybersicilian.exile.rules.realm.world.CompanyView;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Who inherits under each law. {@code law} is false only for the spouse fallback (legitimacy 40, not 100).
 * ELDEST_CHILD (and PARTITION's primary): eldest child, then eldest sibling, then the spouse. ELDEST_KIN: sibling,
 * then child, then spouse. ELECTIVE: the direct vassals vote, weighted P_v·(o+100); the unhappy vote for themselves.
 * APPOINTED: the liege's strongest vassal, else the holding's own, else the eldest adult of the house.
 */
public final class Heirs {
    private Heirs() {
    }

    public record Pick(Person heir, boolean law, boolean viaMarriage) {
    }

    private static final Comparator<Person> ELDEST = Comparator.comparingInt(Person::bornTurn)
            .thenComparing(Person::id);

    /** A reported vacancy. The caller owns eligibility, retirement and leader changes in the current season. */
    public static Optional<PersonId> company(CompanyView.Law law, PersonId holder, Optional<PersonId> leader,
                                              Optional<PersonId> named, java.util.stream.Stream<Person> roster) {
        if (law == CompanyView.Law.LEADER) return leader;
        Optional<PersonId> next = law == CompanyView.Law.HEIR ? named
                : roster.filter(p -> p != null && p.alive()).min(ELDEST).map(Person::id);
        return next.filter(id -> !id.equals(holder)).or(() -> leader);
    }

    static List<Holding> titles(Index ix, Person holder) {
        return ix.heldBy(holder.id()).stream().sorted(Comparator.comparing(Holding::rank).reversed()
                .thenComparing(Holding::id)).toList();
    }

    /** The eldest keeps the primary title. Younger siblings take turns on the remaining titles. */
    static Person partition(List<Person> children, int title) {
        if (title == 0 || children.size() == 1) return children.getFirst();
        return children.get(1 + (title - 1) % (children.size() - 1));
    }

    /** Project the holder's death against the current roster. A partition depends on all the holder's titles. */
    public static Optional<Pick> forecast(Index ix, Holding title, Person holder) {
        if (ix.cultureOf(holder.house()).law() == SuccessionLaw.PARTITION) {
            var children = eligible(ix, ix.children(holder.id()));
            if (!children.isEmpty()) {
                var held = titles(ix, holder);
                for (int i = 0; i < held.size(); i++) {
                    if (title.id().equals(held.get(i).id())) return Optional.of(new Pick(partition(children, i), true, false));
                }
            }
        }
        return pick(ix, title, holder);
    }

    /** Living people whose people may hold land, eldest first. */
    static List<Person> eligible(Index ix, List<Person> ps) {
        return ps.stream().filter(Person::alive).filter(p -> ix.cultureOf(p.house()).landed()).sorted(ELDEST).toList();
    }

    public static Optional<Pick> pick(Index ix, Holding h, Person d) {
        SuccessionLaw law = ix.cultureOf(d.house()).law();
        List<Person> kids = eligible(ix, ix.children(d.id()));
        List<Person> sibs = siblings(ix, d);
        Optional<Pick> chosen = switch (law) {
            case ELDEST_CHILD, PARTITION -> first(kids).or(() -> first(sibs));
            case ELDEST_KIN -> first(sibs).or(() -> first(kids));
            case ELECTIVE -> elect(ix, h, kids, sibs);
            case APPOINTED -> appoint(ix, h, d);
            case LANDLESS -> Optional.empty();
        };
        if (chosen.isPresent() || law == SuccessionLaw.LANDLESS) return chosen;
        return d.spouse().map(ix::person).filter(s -> eligible(ix, List.of(s)).size() == 1)
                .map(s -> new Pick(s, false, true));
    }

    private static Optional<Pick> first(List<Person> ps) {
        return ps.isEmpty() ? Optional.empty() : Optional.of(new Pick(ps.get(0), true, false));
    }

    static List<Person> siblings(Index ix, Person d) {
        Set<Person> out = new LinkedHashSet<>();
        d.father().ifPresent(f -> out.addAll(ix.children(f)));
        d.mother().ifPresent(m -> out.addAll(ix.children(m)));
        out.removeIf(p -> p.id().equals(d.id()));
        return eligible(ix, new ArrayList<>(out));
    }

    private static Optional<Pick> elect(Index ix, Holding h, List<Person> kids, List<Person> sibs) {
        List<Person> kin = new ArrayList<>(kids.stream().filter(ix::adult).toList());
        kin.addAll(sibs.stream().filter(ix::adult).toList());
        Optional<Person> eldestKin = kin.stream().min(ELDEST);
        Map<Person, Long> votes = new HashMap<>();
        for (Holding v : ix.vassals(h)) {
            if (v.holder().isEmpty() || v.holder().equals(h.holder())) continue;
            Person vh = ix.person(v.holder().get());
            if (vh == null || !vh.alive() || !ix.cultureOf(vh.house()).landed()) continue;
            Person choice = v.opinion() < 0 || eldestKin.isEmpty() ? vh : eldestKin.get();
            votes.merge(choice, ix.power(v) * (v.opinion() + 100) + 1, Long::sum);
        }
        if (votes.isEmpty()) return first(kids).or(() -> first(sibs));
        return votes.entrySet().stream().max(Map.Entry.<Person, Long>comparingByValue()
                        .thenComparing(Map.Entry::getKey, Comparator.comparing(Person::id).reversed()))
                .map(e -> new Pick(e.getKey(), true, false));
    }

    private static Optional<Pick> appoint(Index ix, Holding h, Person d) {
        Optional<Holding> liege = h.liege().map(ix::holding);
        Optional<Person> pick = liege.flatMap(l -> strongest(ix, ix.vassals(l), h));
        if (pick.isEmpty()) pick = strongest(ix, ix.vassals(h), h);
        if (pick.isEmpty()) pick = eligible(ix, ix.members(d.house())).stream().filter(ix::adult).findFirst();
        return pick.map(p -> new Pick(p, true, false));
    }

    /**
     * A landless cadet to hold new land for the realm: the ruler's youngest adult child who holds nothing and is not
     * the eldest, else any adult of the house who holds nothing (never the ruler or the eldest child).
     */
    public static Optional<Person> cadet(Index ix, HouseId house, Holding realm) {
        Person ruler = ix.person(realm.holder().get());
        List<Person> kids = ix.children(ruler.id()).stream().filter(Person::alive)
                .filter(k -> k.house().equals(house)).toList();
        Optional<Person> pick = kids.stream().skip(1).filter(ix::adult).filter(k -> ix.heldBy(k.id()).isEmpty())
                .max(ELDEST);
        if (pick.isPresent()) return pick;
        Optional<PersonId> eldest = kids.stream().findFirst().map(Person::id);
        return ix.members(house).stream().filter(ix::adult).filter(p -> ix.heldBy(p.id()).isEmpty())
                .filter(p -> !Optional.of(p.id()).equals(eldest) && !p.id().equals(ruler.id())).findFirst();
    }

    private static Optional<Person> strongest(Index ix, List<Holding> among, Holding not) {
        Holding best = null;
        for (Holding v : among) {
            if (v.id().equals(not.id()) || v.holder().isEmpty() || v.holder().equals(not.holder())) continue;
            Person p = ix.person(v.holder().get());
            if (p == null || !p.alive() || !ix.adult(p) || !ix.cultureOf(p.house()).landed()) continue;
            if (best == null || ix.power(v) > ix.power(best)) best = v;
        }
        return best == null ? Optional.empty() : Optional.of(ix.person(best.holder().get()));
    }
}

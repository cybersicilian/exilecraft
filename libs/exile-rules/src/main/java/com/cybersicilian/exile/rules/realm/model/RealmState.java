package com.cybersicilian.exile.rules.realm.model;

import com.cybersicilian.exile.rules.realm.history.Lineage;
import com.cybersicilian.exile.rules.realm.model.Ids.Id;

import java.util.Comparator;
import java.util.List;
import java.util.function.Function;

/**
 * Everything the realm layer owns, one immutable snapshot. Every list is sorted (by id, or by the record's ORDER),
 * which {@link #checkSorted()} enforces at the codec boundary.
 */
public record RealmState(int version, int turn, int nextId, List<Holding> holdings, List<House> houses,
                         List<Person> people, List<Lineage> lineages, List<Claim> claims, List<Grudge> grudges,
                         List<War> wars, List<Pact> pacts, List<PendingSiege> pending, List<Artifact> artifacts,
                         List<Site> sites, List<Beast> beasts, List<Plot> plots, DeJure deJure) {
    public RealmState {
        holdings = List.copyOf(holdings);
        houses = List.copyOf(houses);
        people = List.copyOf(people);
        lineages = List.copyOf(lineages);
        claims = List.copyOf(claims);
        grudges = List.copyOf(grudges);
        wars = List.copyOf(wars);
        pacts = List.copyOf(pacts);
        pending = List.copyOf(pending);
        artifacts = List.copyOf(artifacts);
        sites = List.copyOf(sites);
        beasts = List.copyOf(beasts);
        plots = List.copyOf(plots);
    }

    /** Throws if any list is out of order or holds a duplicate key. */
    public RealmState checkSorted() {
        byId(holdings, Holding::id, "holdings");
        byId(houses, House::id, "houses");
        byId(people, Person::id, "people");
        byId(lineages, Lineage::id, "lineages");
        byId(grudges, Grudge::id, "grudges");
        byId(wars, War::id, "wars");
        byId(artifacts, Artifact::id, "artifacts");
        byId(sites, Site::id, "sites");
        byId(beasts, Beast::id, "beasts");
        byId(plots, Plot::id, "plots");
        strict(claims, Claim.ORDER, "claims");
        strict(pacts, Pact.ORDER, "pacts");
        strict(pending, PendingSiege.ORDER, "pending");
        return this;
    }

    private static <T> void byId(List<T> xs, Function<T, ? extends Id> id, String what) {
        strict(xs, Comparator.comparingInt(x -> id.apply(x).v()), what);
    }

    private static <T> void strict(List<T> xs, Comparator<T> order, String what) {
        for (int i = 1; i < xs.size(); i++) {
            if (order.compare(xs.get(i - 1), xs.get(i)) >= 0) {
                throw new IllegalArgumentException(what + " not sorted at " + i);
            }
        }
    }
}

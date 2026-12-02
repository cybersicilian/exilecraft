package com.cybersicilian.exile.rules.realm.people;

import com.cybersicilian.exile.rules.realm.model.Ids.CultureId;
import com.cybersicilian.exile.rules.realm.world.Feature;

import java.util.Collections;
import java.util.List;
import java.util.SortedMap;
import java.util.SortedSet;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * A people, as data. No step switches on a people: every difference between Settlers, the Hollowed dominion, the
 * friendly factions and Starwatch is a value here, loaded by Legends from {@code realm/peoples/*.json}.
 *
 * @param fairTithe      the tithe its vassals think fair, permille of income
 * @param levyShare      permille of a town's people who answer a levy
 * @param baseline       resting opinion of its vassals for their liege
 * @param aggression     permille weight on the war score
 * @param conquest       declares on neighbours without a claim
 * @param sacks          a won siege sacks rather than takes
 * @param claimMemory    turns a LOST or MARRIAGE claim is remembered
 * @param grudgeDecay    heat lost per turn
 * @param maxWarTurns    a war older than this ends in white peace
 * @param fertility      permille chance per season a fed couple has a child
 * @param landed         may hold titles at all
 * @param marriesWith    peoples it marries into (itself is always allowed when landed)
 * @param alwaysHostile  peoples it is always at odds with
 * @param prefers        land kind tags it founds on first
 * @param materials      {@code #c:} tags its artifacts are made of
 * @param settlesBy      features it seats its houses and founds its hamlets by, most wanted first (a ford, a harbour,
 *                       an ore body); empty means it takes any free site
 */
public record Culture(CultureId id, SuccessionLaw law, int fairTithe, int levyShare, int baseline, int aggression,
                      boolean conquest, boolean sacks, int claimMemory, int grudgeDecay, int maxWarTurns,
                      int fertility, int maxChildren, boolean landed, SortedSet<CultureId> marriesWith,
                      SortedSet<CultureId> alwaysHostile, List<String> prefers,
                      SortedMap<TraitTag, Integer> rulerTraitWeights, RankNames names, List<String> materials,
                      List<Feature.Kind> settlesBy) {
    public Culture {
        marriesWith = Collections.unmodifiableSortedSet(new TreeSet<>(marriesWith));
        alwaysHostile = Collections.unmodifiableSortedSet(new TreeSet<>(alwaysHostile));
        prefers = List.copyOf(prefers);
        rulerTraitWeights = Collections.unmodifiableSortedMap(new TreeMap<>(rulerTraitWeights));
        materials = List.copyOf(materials);
        settlesBy = List.copyOf(settlesBy);
    }

    /** The same people, its words and names replaced. */
    public Culture with(RankNames n) {
        return new Culture(id, law, fairTithe, levyShare, baseline, aggression, conquest, sacks, claimMemory, grudgeDecay,
                maxWarTurns, fertility, maxChildren, landed, marriesWith, alwaysHostile, prefers, rulerTraitWeights, n,
                materials, settlesBy);
    }

    public boolean marries(Culture other) {
        return marriesWith.contains(other.id) && other.marriesWith.contains(id);
    }

    /** How much this people wants a site on {@code k}: 0 for none, more for earlier in {@link #settlesBy}. */
    public int wants(Feature.Kind k) {
        int i = settlesBy.indexOf(k);
        return i < 0 ? 0 : settlesBy.size() - i;
    }

    public boolean hostileTo(Culture other) {
        return alwaysHostile.contains(other.id) || other.alwaysHostile.contains(id);
    }
}

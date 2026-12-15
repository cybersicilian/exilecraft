package com.cybersicilian.exile.rules.realm.model;

import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import com.cybersicilian.exile.rules.realm.people.TraitTag;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * A named member of a house. {@code given} is the entry the core picked from its people's
 * {@code RankNames.given()} at birth (a plain word or lang key; "" only for records older than names), stored so
 * every reader (Chronicle, rumours, the Archive, the simulation server) renders the same name forever.
 * {@code ordinal} is which bearer of that name in the house this is (1 for the first; a second Kestra of the house,
 * named for her grandmother, is 2 and renders "Kestra II"); it belongs to the person, never to the house. Ages count
 * in turns (seasons); {@code diedTurn} 0 means living.
 */
public record Person(PersonId id, HouseId house, String given, int ordinal, int bornTurn, int diedTurn, Sex sex,
                     Optional<PersonId> mother, Optional<PersonId> father, Optional<PersonId> spouse,
                     Set<TraitTag> traits, List<String> deeds, Optional<String> epithetKey) {
    public enum Sex { FEMALE, MALE }

    public Person {
        traits = traits.isEmpty() ? EnumSet.noneOf(TraitTag.class) : EnumSet.copyOf(traits);
        deeds = List.copyOf(deeds);
        given = given == null ? "" : given;
        ordinal = Math.max(1, ordinal);
    }

    public boolean alive() {
        return diedTurn == 0;
    }

    public int age(int turn) {
        return turn - bornTurn;
    }

    public boolean has(TraitTag t) {
        return traits.contains(t);
    }

    /**
     * Dead from this turn. {@code diedTurn} 0 means living, so a death in the founding season (turn 0) is written
     * under turn 1: the dead stay dead (as the Rust ledger's {@code died_in}).
     */
    public Person died(int turn) {
        return new Person(id, house, given, ordinal, bornTurn, Math.max(1, turn), sex, mother, father, spouse, traits, deeds,
                epithetKey);
    }

    public Person married(PersonId to) {
        return new Person(id, house, given, ordinal, bornTurn, diedTurn, sex, mother, father, Optional.of(to), traits,
                deeds, epithetKey);
    }

    /** The same person, now of another house (a player's character changing company). */
    public Person inHouse(HouseId h) {
        return new Person(id, h, given, ordinal, bornTurn, diedTurn, sex, mother, father, spouse, traits, deeds,
                epithetKey);
    }

    public Person withDeed(String deed) {
        List<String> d = new ArrayList<>(deeds);
        d.add(deed);
        return new Person(id, house, given, ordinal, bornTurn, diedTurn, sex, mother, father, spouse, traits, d,
                epithetKey);
    }

    public Person withEpithet(String key) {
        return new Person(id, house, given, ordinal, bornTurn, diedTurn, sex, mother, father, spouse, traits, deeds,
                Optional.of(key));
    }

    public long deedCount(String deed) {
        return deeds.stream().filter(deed::equals).count();
    }
}

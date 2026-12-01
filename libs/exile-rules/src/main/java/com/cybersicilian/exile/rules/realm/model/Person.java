package com.cybersicilian.exile.rules.realm.model;

import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import com.cybersicilian.exile.rules.realm.people.TraitTag;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** A named member of a house. Ages count in turns (seasons); {@code diedTurn} 0 means living. */
public record Person(PersonId id, HouseId house, int bornTurn, int diedTurn, Sex sex, Optional<PersonId> mother,
                     Optional<PersonId> father, Optional<PersonId> spouse, Set<TraitTag> traits, List<String> deeds,
                     Optional<String> epithetKey) {
    public enum Sex { FEMALE, MALE }

    public Person {
        traits = traits.isEmpty() ? EnumSet.noneOf(TraitTag.class) : EnumSet.copyOf(traits);
        deeds = List.copyOf(deeds);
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

    public Person died(int turn) {
        return new Person(id, house, bornTurn, turn, sex, mother, father, spouse, traits, deeds, epithetKey);
    }

    public Person married(PersonId to) {
        return new Person(id, house, bornTurn, diedTurn, sex, mother, father, Optional.of(to), traits, deeds,
                epithetKey);
    }

    public Person withDeed(String deed) {
        List<String> d = new ArrayList<>(deeds);
        d.add(deed);
        return new Person(id, house, bornTurn, diedTurn, sex, mother, father, spouse, traits, d, epithetKey);
    }

    public Person withEpithet(String key) {
        return new Person(id, house, bornTurn, diedTurn, sex, mother, father, spouse, traits, deeds, Optional.of(key));
    }

    public long deedCount(String deed) {
        return deeds.stream().filter(deed::equals).count();
    }
}

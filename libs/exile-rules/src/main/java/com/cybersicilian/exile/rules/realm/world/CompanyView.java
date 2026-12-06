package com.cybersicilian.exile.rules.realm.world;

import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.Person;

import java.util.List;
import java.util.Optional;

/**
 * A company as the game has it this season (docs/companies.md, docs/plans/ck3-layer.md): its key, the land its seat
 * town stands on (a town its members chartered, if any) and its members. A character in no house is reported as a
 * company of one ({@code c:} and the character id), so every character has a house in the records. The game reports
 * every company it keeps, asleep members too; a company left out of a report that names any has disbanded.
 */
public record CompanyView(String company, Optional<LandId> seat, List<Member> members) {
    public CompanyView {
        members = List.copyOf(members);
    }

    /** One character. The company's leader holds its titles; with no leader reported, its eldest seat does. */
    public record Member(String character, Person.Sex sex, boolean leader) {
    }
}

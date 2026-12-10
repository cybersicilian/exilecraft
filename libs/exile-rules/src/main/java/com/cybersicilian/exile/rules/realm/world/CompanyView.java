package com.cybersicilian.exile.rules.realm.world;

import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.Person;

import java.util.List;
import java.util.Optional;

/**
 * A company as the game has it this season (docs/companies.md, docs/plans/ck3-layer.md): its key, the land its seat
 * town stands on (a town its members chartered, if any), its members, the law its titles pass by and the heir it named
 * (a member's character id). A character in no house is reported as a company of one ({@code c:} and the character
 * id), so every character has a house in the records. The game reports every company it keeps, asleep members too; a
 * company left out of a report that names any has disbanded, and a seated character left out of every company has
 * left the game: their seat retires (#2317).
 */
public record CompanyView(String company, Optional<LandId> seat, List<Member> members, Law law, Optional<String> heir) {
    public CompanyView {
        members = List.copyOf(members);
        law = law == null ? Law.LEADER : law;
        heir = heir == null ? Optional.empty() : heir;
    }

    /** A company that keeps the default law (titles follow the leader) and names no heir. */
    public CompanyView(String company, Optional<LandId> seat, List<Member> members) {
        this(company, seat, members, Law.LEADER, Optional.empty());
    }

    /** One character. The company's leader holds its titles; with no leader reported, its eldest seat does. */
    public record Member(String character, Person.Sex sex, boolean leader) {
    }

    /**
     * How a players' house passes its titles (#2317). LEADER: they follow the house's leader, passing whenever the
     * lead changes. HEIR: they stay with whoever holds them until that character is gone (retired, dead or left the
     * house), then go to the named heir if a member, else the leader. ELDEST: as HEIR, but to the member longest in
     * the records, else the leader.
     */
    public enum Law { LEADER, HEIR, ELDEST }
}

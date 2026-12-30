package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.company.Company;
import java.util.UUID;

/** Server-only permission check. Never accept an account UUID from a client. */
final class HouseOffice {
    private HouseOffice() {}
    static UUID mandate(Company group,UUID character) {
        if(group==null || group.kind()!=Company.Kind.HOUSE) return null;
        return group.member(character).filter(m->m.rank()==Company.Rank.OFFICER || m.rank()==Company.Rank.LEADER)
            .map(member->group.id()).orElse(null);
    }
}

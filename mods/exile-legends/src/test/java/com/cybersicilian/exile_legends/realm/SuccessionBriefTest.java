package com.cybersicilian.exile_legends.realm;

import com.cybersicilian.exile.rules.realm.model.Ids;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.world.CompanyView.Law;
import com.cybersicilian.exile_legends.realm.SuccessionBrief.Candidate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static com.cybersicilian.exile_legends.realm.SuccessionBrief.vacancy;
import static org.junit.jupiter.api.Assertions.*;

class SuccessionBriefTest {
    private static Candidate seat(int id, int born, boolean leader, boolean named, int died) {
        return new Candidate(new Person(new Ids.PersonId(id), new Ids.HouseId(1), "Lark", 1, born, died,
                Person.Sex.FEMALE, Optional.empty(), Optional.empty(), Optional.empty(), Set.of(), List.of(),
                Optional.empty()), leader, named);
    }

    @Test void aVacantSeatUsesTheLivingRosterAndHouseLaw() {
        var holder = seat(1, 0, false, false, 0);
        var leader = seat(2, 30, true, false, 0);
        var elder = seat(3, 10, false, false, 0);
        var chosen = seat(4, 20, false, true, 0);
        var dead = seat(6, 1, false, true, 3);
        var roster = List.of(holder, leader, chosen, seat(5, 10, false, false, 0), elder, dead);
        var id = holder.person().id();
        assertEquals(chosen.person(), vacancy(Law.HEIR, roster, id).successor().orElseThrow());
        assertEquals(elder.person(), vacancy(Law.ELDEST, roster, id).successor().orElseThrow());
        assertEquals(leader.person(), vacancy(Law.LEADER, roster, id).successor().orElseThrow());
        assertEquals(leader.person(), vacancy(Law.HEIR, List.of(holder, dead, leader), id).successor().orElseThrow());
        for (var law : Law.values()) assertTrue(vacancy(law, List.of(holder, dead), id).successor().isEmpty());
    }

    @Test void aDepartingLeaderLeavesTheFirstReportedSeatInCharge() {
        var holder = seat(1, 0, true, true, 0);
        var first = seat(4, 30, false, false, 0);
        var older = seat(2, 10, false, false, 0);
        for (var law : List.of(Law.HEIR, Law.LEADER)) {
            var forecast = vacancy(law, List.of(holder, first, older), holder.person().id());
            assertEquals(first.person(), forecast.successor().orElseThrow());
            assertTrue(forecast.reason().contains("first reported seat"));
        }
    }
}

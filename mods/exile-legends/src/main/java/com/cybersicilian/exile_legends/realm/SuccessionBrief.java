package com.cybersicilian.exile_legends.realm;

import com.cybersicilian.exile.rules.realm.calc.Index;
import com.cybersicilian.exile.rules.realm.model.*;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import com.cybersicilian.exile.rules.realm.step.Heirs;
import com.cybersicilian.exile.rules.realm.world.CompanyView;
import java.util.*;
import static com.cybersicilian.exile_legends.realm.CouncilFolio.words;

/** A conditional forecast. A missing seat cannot be counted as a successor until the next report. */
final class SuccessionBrief {
    record Candidate(Person person, boolean leader, boolean named) {}
    record Forecast(Optional<Person> successor, String reason) {}

    static Forecast vacancy(CompanyView.Law law, List<Candidate> roster, PersonId holder) {
        var remaining = roster.stream().filter(c -> c.person.alive() && !c.person.id().equals(holder)).toList();
        var first = remaining.stream().filter(Candidate::leader).findFirst();
        var leader = first.or(() -> remaining.stream().findFirst()).map(c -> c.person.id());
        var named = remaining.stream().filter(Candidate::named).map(c -> c.person.id()).findFirst();
        var next = Heirs.company(law, holder, leader, named, remaining.stream().map(Candidate::person))
                .flatMap(id -> remaining.stream().map(Candidate::person).filter(p -> p.id().equals(id)).findFirst());
        String reason = switch (law) {
            case ELDEST -> "The longest serving eligible member inherits when the holder leaves.";
            case HEIR -> named.isPresent() ? "The named heir succeeds when the holder leaves."
                    : "No eligible named heir. Leadership decides the succession.";
            case LEADER -> "The title follows the leadership. A change of leader transfers it.";
        };
        if (first.isEmpty() && next.isPresent() && law != CompanyView.Law.ELDEST
                && (law != CompanyView.Law.HEIR || named.isEmpty())) {
            reason += " With no remaining leader, this estimate uses the first reported seat.";
        }
        return new Forecast(next, reason);
    }

    static String describe(Index ix, CompanyView company, RealmPages.Names names, Holding title, Person ruler) {
        String family = ruler.spouse().map(names::person).map(n -> "Consort  " + n + "\n").orElse("");
        if (!ix.seated(ruler.id())) {
            var choice = Heirs.forecast(ix, title, ruler);
            return "House Custom  " + words(ix.cultureOf(ruler.house()).law().name())
                    + "\nFirst in Line  " + choice.map(p -> names.person(p.heir().id())).orElse("Unsettled")
                    + (family.isEmpty() ? "" : "\n" + family.stripTrailing())
                    + choice.filter(Heirs.Pick::viaMarriage).map(p -> "\nMarriage succession sets legitimacy to 40.").orElse("");
        }
        var roster = new ArrayList<Candidate>();
        for (var member : company.members()) {
            ix.s.seats().stream().filter(s -> s.character().equals(member.character())).findFirst()
                    .map(s -> ix.person(s.person())).filter(p -> ruler.house().equals(p.house()))
                    .ifPresent(p -> roster.add(new Candidate(p, member.leader(), company.heir().filter(member.character()::equals).isPresent())));
        }
        var forecast = vacancy(company.law(), roster, ruler.id());
        return "On Vacancy  " + forecast.successor.map(p -> names.person(p.id())).orElse("Unsettled")
                + "\nSuccession  " + words(company.law().name())
                + (family.isEmpty() ? "" : "\n" + family.stripTrailing())
                + "\n" + forecast.reason + (forecast.successor.isEmpty()
                ? "\nReview leadership and eligible seats in the Company Ledger before the next succession." : "");
    }
}

package com.cybersicilian.exile_legends.realm;

import com.cybersicilian.exile.rules.company.Company;
import com.cybersicilian.exile.rules.realm.calc.Index;
import com.cybersicilian.exile.rules.realm.court.Ask;
import com.cybersicilian.exile.rules.realm.court.Council;
import com.cybersicilian.exile.rules.realm.court.Docket;
import com.cybersicilian.exile.rules.realm.court.Office;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.Ids.HoldingId;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.people.TraitTag;
import com.cybersicilian.exile.rules.realm.step.Forecast;
import com.cybersicilian.exile.rules.realm.step.Regard;
import com.cybersicilian.exile.rules.realm.world.PlayerOrder;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import static com.cybersicilian.exile_legends.realm.CouncilFolio.share;
import static com.cybersicilian.exile_legends.realm.CouncilFolio.words;
import static com.cybersicilian.exile_legends.realm.CouncilNetwork.Tab.*;

/** Advisers explain a choice. Season changes, including unattended database turns, never manufacture a signature. */
final class CourtAdvice {
    private final CouncilFolio book;
    private final Index ix;
    private final RealmPages.Names names;
    private final HouseId house;
    private final Docket docket;
    private final Map<Office, Person> advisers = new EnumMap<>(Office.class);
    private final Map<HoldingId, Ask.Demand> petitions = new HashMap<>();
    private final Map<HoldingId, Forecast.Press> claims = new HashMap<>();

    CourtAdvice(CouncilFolio book, Index ix, RealmPages.Names names, HouseId house) {
        this.book = book;
        this.ix = ix;
        this.names = names;
        this.house = house;
        this.docket = Docket.of(ix, house, Integer.MAX_VALUE);
        for (var ask : docket.asks()) {
            if (ask instanceof Ask.Demand d) petitions.put(d.faction().liege().id(), d);
            if (ask instanceof Ask.Press p) claims.put(p.press().claim().on(), p.press());
        }
    }

    static boolean eligible(Index ix, HouseId house, PersonId candidate) {
        Person p = ix.person(candidate);
        return p != null && p.alive() && p.house().equals(house) && ix.adult(p);
    }

    void offices() {
        var adults = ix.members(house).stream().filter(p -> eligible(ix, house, p.id()))
                .sorted(Comparator.comparing(Person::id)).toList();
        boolean sign = book.rank.above(Company.Rank.MEMBER);
        for (Office office : List.of(Office.STEWARD, Office.CHANCELLOR)) {
            String name = words(office.name());
            var prior = RealmOrders.register().holder(house, office);
            var acting = prior.filter(id -> eligible(ix, house, id)).map(ix::person);
            acting.or(() -> ix.ruler(house)).ifPresent(p -> advisers.put(office, p));
            String rule = role(office, traits(office));
            String body = rule + " Advice changes immediately. Only a player can sign a ruling."
                    + (sign ? "" : " The house leader and officers can change advisers.");
            if (prior.isPresent() && sign) {
                book.offer(OFFICES, name, adviser(office), body + " Return this office to the ruler’s judgment.",
                        "Recall Adviser", new CouncilFolio.Appointment(house, office, prior, Optional.empty()));
            } else book.note(OFFICES, name, adviser(office), body);
            if (!sign) continue;
            for (Person p : adults) {
                if (prior.filter(p.id()::equals).isPresent()) continue;
                String who = names.person(p.id());
                String decision = name + "  " + adviser(office) + " → " + who
                        + "\n\nCurrent Advice\n" + rule + "\n\nIf Appointed\n" + role(office, p.traits())
                        + " This changes advice only. Signed orders stand.";
                book.offer(OFFICES, who, name, decision, "Appoint " + name,
                        new CouncilFolio.Appointment(house, office, prior, Optional.of(p.id())));
            }
        }
    }

    private String role(Office office, Set<TraitTag> traits) {
        if (office == Office.STEWARD) return traits.contains(TraitTag.GREEDY) || traits.contains(TraitTag.PROUD)
                ? "A proud or greedy steward recommends concessions only against factions at 80% of your strength or more."
                : "This steward recommends reducing tithes for factions strong enough to demand relief.";
        return "This chancellor recommends a marriage from score " + ix.c.tuning().marryScore() + "."
                + (traits.contains(TraitTag.PROUD) ? " Pride rules out marrying down." : " Rank alone will not rule it out.");
    }

    private Set<TraitTag> traits(Office office) {
        return advisers.containsKey(office) ? advisers.get(office).traits() : Set.of();
    }
    private String adviser(Office office) {
        return advisers.containsKey(office) ? names.person(advisers.get(office).id()) : "House Custom";
    }

    private String advice(Ask ask, String yes, String no) {
        return adviser(ask.office()) + " advises " + (Council.alone(ask, traits(ask.office()), ix.c.tuning())
                .orElse(false) ? yes : no) + ".";
    }

    void warnings() {
        for (var a : docket.by(Office.SPYMASTER)) if (a instanceof Ask.Warning w) {
            book.decree(COURT, words(w.sign().name()), "Warning",
                    "Sign seen in season " + w.signTurn() + ". The plot could strike from season " + w.soonest()
                    + ". Exposure can end it and leave a grudge.", "Expose Plot", house, PlayerOrder.Kind.EXPOSE, w.plot().v());
        }
    }

    Optional<Forecast.Press> press(Holding on) { return Optional.ofNullable(claims.get(on.id())); }

    void vassal(Holding liege, Holding v) {
        Forecast.mood(ix, v).ifPresent(m -> {
            String why = m.why().entrySet().stream()
                    .map(e -> words(e.getKey().name()) + " " + (e.getValue() > 0 ? "+" : "") + e.getValue())
                    .collect(Collectors.joining(" · "));
            String cause = m.why().containsKey(Regard.FAMINE)
                    ? " In a hungry vassal seat, eight days of food in the liege’s seat can turn neglect into relief." : "";
            var demand = petitions.get(liege.id());
            boolean joined = demand != null && demand.faction().members().stream().anyMatch(g -> g.id().equals(v.id()));
            String rate = joined ? " Relief would cut this to " + share(v.titheRatePermille() * 7 / 10) + "." : "";
            String detail = names.person(v.holder().orElseThrow()) + " owes " + share(v.titheRatePermille()) + " to "
                    + names.holding(liege) + ". Fair share · " + share(ix.culture(v.culture()).fairTithe()) + "." + rate
                    + "\nEstimated opinion " + v.opinion() + " → " + m.opinion() + ". Pressures on the target · " + why
                    + "." + cause + (m.lowSeasons() > 0 ? " Low for " + m.lowSeasons() + " seasons if unchanged." : "");
            book.note(TITLES, names.person(v.holder().orElseThrow()) + " · " + names.holding(v), v.opinion() + " → " + m.opinion(), detail);
            if (m.opinion() <= ix.c.tuning().lowOpinion()) book.note(COURT, names.holding(v), "Discontent", detail);
        });
    }

    boolean petition(Holding g) {
        Ask.Demand demand = petitions.get(g.id());
        if (demand == null) return false;
        var f = demand.faction();
        book.note(COURT, names.holding(g), "Demand", words(f.grievance().name()) + " · " + f.members().size()
                + " vassals have an estimated " + f.power() + " power against " + f.own() + " of your own. "
                + advice(demand, "granting relief", "refusing relief")
                + " A single ruling answers every demand. Check Titles for each proposed rate.");
        return true;
    }

    void matches() {
        var offered = new java.util.HashSet<PersonId>();
        for (var a : docket.by(Office.CHANCELLOR)) if (a instanceof Ask.Match proposal) {
            var m = proposal.match();
            String who = names.person(m.heir().id());
            if (offered.add(m.heir().id())) book.decree(COURT, who, "Suitors",
                    "Let " + who + " consider the strongest suitable match. The court may find no agreement.",
                    "Consider Offers", house, PlayerOrder.Kind.ACCEPT, m.heir().id().v());
            String spouse = names.person(m.with().id());
            book.decree(COURT, spouse, "Score " + m.score(), "Seek a match with " + spouse + " of "
                    + names.house(m.with().house()) + ". First eligible now · " + who + ". "
                    + advice(proposal, "this match", "waiting") + " The spouse joins your house. Marriage can end grudges, "
                    + "create an alliance and give both houses claims.", "Seek Marriage", house, PlayerOrder.Kind.MARRY,
                    m.with().id().v());
        }
    }
}

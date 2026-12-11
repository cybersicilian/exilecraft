package com.cybersicilian.exile.rules.story.facts;

import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.Death;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.PersonBorn;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.PersonDied;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import com.cybersicilian.exile.rules.realm.model.Site;
import com.cybersicilian.exile.rules.story.Ref;
import com.cybersicilian.exile.rules.story.StoryWorld;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Each site's account (#1634): its name, who built it and in whose days, who kept it last, who died there, when it was
 * built and fell, and the Chronicle's lines at it, all named through {@link FactText.Names} as the Chronicle names them.
 * Nothing is drawn at random: the same history gives the same accounts.
 */
public final class SiteAccounts {
    /** The Chronicle lines an account keeps, the latest. */
    public static final int LINES = 6;

    private SiteAccounts() {
    }

    /**
     * @param told the Chronicle's lines by site id, dated, oldest first ({@code Prehistory.Line#site}); a site with none
     *             is told by its record alone
     */
    public static List<SiteAccount> of(StoryWorld w, FactText.Names n, Map<Integer, List<String>> told) {
        Map<Integer, List<RealmEvent>> at = SiteStories.at(w);
        return w.s.sites().stream().sorted(Comparator.comparingInt(s -> s.id().v()))
                .map(s -> of(s, at.getOrDefault(s.id().v(), List.of()), told.getOrDefault(s.id().v(), List.of()), w, n))
                .toList();
    }

    static SiteAccount of(Site s, List<RealmEvent> here, List<String> told, StoryWorld w, FactText.Names n) {
        Optional<RealmEvent> built = real(w, s.made().eventId());
        Optional<RealmEvent> fell = s.fell().flatMap(f -> real(w, f.by().eventId()));
        Optional<HouseId> house = s.house().filter(h -> w.resolves(Ref.of(h)));
        int madeTurn = s.made().turn();
        List<PersonDied> died = here.stream().filter(e -> e instanceof PersonDied d && named(w, d.person()))
                .map(PersonDied.class::cast).toList();
        List<String> dead = died.stream().sorted(Comparator.comparing((PersonDied d) -> d.death() == Death.AGE)
                        .thenComparing(Comparator.comparingInt(PersonDied::turn).reversed()))
                .limit(SiteStories.DEAD).map(d -> person(n, d.person())).toList();
        Optional<PersonId> keeper = died.stream().reduce((a, b) -> b).map(PersonDied::person)
                .or(() -> here.stream().filter(e -> e instanceof PersonBorn b && named(w, b.person().id()))
                        .map(e -> ((PersonBorn) e).person().id()).reduce((a, b) -> b));
        List<String> lines = told.size() > LINES ? told.subList(told.size() - LINES, told.size()) : told;
        return new SiteAccount(s.id().v(), s.kind(), s.builder().v(), n.name(Ref.of(s.id())),
                house.map(h -> n.name(Ref.of(h))), house.flatMap(h -> elder(w, h, madeTurn)).map(p -> person(n, p)),
                keeper.map(p -> person(n, p)), dead, built.map(e -> n.when(e.turn())),
                fell.flatMap(e -> s.fell().map(f -> new SiteAccount.Fall(n.when(e.turn()), f.how()))), lines);
    }

    /** The eldest of a house alive in a season: in whose days its house built a place. */
    static Optional<PersonId> elder(StoryWorld w, HouseId h, int turn) {
        record Life(PersonId id, int born, int died) {
            boolean at(int t) {
                return born <= t && (died == 0 || died > t);
            }
        }
        return Stream.concat(
                        w.s.people().stream().filter(p -> p.house().equals(h)).map(p -> new Life(p.id(), p.bornTurn(), p.diedTurn())),
                        w.s.lineages().stream().filter(l -> l.house().equals(h)).map(l -> new Life(l.id(), l.bornTurn(), l.diedTurn())))
                .filter(l -> l.at(turn)).filter(l -> named(w, l.id()))
                .min(Comparator.comparingInt(Life::born).thenComparingInt(l -> l.id().v())).map(Life::id);
    }

    private static boolean named(StoryWorld w, PersonId p) {
        return w.resolves(Ref.of(p));
    }

    private static String person(FactText.Names n, PersonId p) {
        return n.name(Ref.of(p));
    }

    private static Optional<RealmEvent> real(StoryWorld w, long id) {
        return id >= 0 ? w.event(id) : Optional.empty();
    }
}

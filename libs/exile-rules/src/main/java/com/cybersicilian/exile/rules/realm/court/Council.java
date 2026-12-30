package com.cybersicilian.exile.rules.realm.court;

import com.cybersicilian.exile.rules.realm.Tuning;
import com.cybersicilian.exile.rules.realm.calc.Index;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.people.TraitTag;
import com.cybersicilian.exile.rules.realm.step.Forecast;
import com.cybersicilian.exile.rules.realm.world.PlayerOrder;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Advice for the player and pure simulations of a court left to its own devices (#1927).
 * The live table consumes advice only. Its reviewed deeds are the only orders sent to the server.
 */
public final class Council {
    private Council() {
    }

    /** Who sits in an office, by the realm's leanings. The glue maps a townsperson's traits to these. */
    public record Seat(Office office, Set<TraitTag> leanings) {
        public Seat {
            leanings = Set.copyOf(leanings);
        }
    }

    /** Players' word on one ask at court, by its {@link Ask#key()}. */
    public record Ruling(String ask, boolean yes) {
    }

    /** Who settled an ask: players at court, the council on its own, or no one (it waits for players). */
    public enum By { PLAYERS, COUNCIL, NO_ONE }

    /** An ask and its answer this season, as a court day or the map table shows it before the turn. */
    public record Answer(Ask ask, boolean yes, By by) {
    }

    /**
     * What the council answers on its own; empty where only players decide (claims, signs, discontent). The steward
     * remits unless proud or greedy (then only to a faction with 80% of the liege's own strength); the chancellor weds
     * at the score an NPC house weds at, never below the heir's rank if proud.
     */
    public static Optional<Boolean> alone(Ask a, Set<TraitTag> leanings, Tuning t) {
        return switch (a) {
            case Ask.Demand d -> Optional.of(Forecast.grants(d.faction().power(), d.faction().own(), keeps(leanings)));
            case Ask.Match m -> Optional.of(m.match().score() >= t.marryScore()
                    && !(leanings.contains(TraitTag.PROUD) && m.match().withRank() < m.match().heirRank()));
            case Ask.Discontent x -> Optional.empty();
            case Ask.Press x -> Optional.empty();
            case Ask.Warning x -> Optional.empty();
        };
    }

    /** Every ask's answer: players' ruling, else the seat's, else none. */
    public static List<Answer> answers(Docket d, List<Seat> seats, List<Ruling> rulings, Set<TraitTag> ruler,
                                       Tuning t) {
        Map<String, Boolean> said = new HashMap<>();
        for (Ruling r : rulings) said.putIfAbsent(r.ask(), r.yes());
        List<Answer> out = new ArrayList<>();
        for (Ask a : d.asks()) {
            Boolean p = said.get(a.key());
            if (p != null) {
                out.add(new Answer(a, p, By.PLAYERS));
                continue;
            }
            Optional<Boolean> c = alone(a, leanings(a.office(), seats, ruler), t);
            out.add(new Answer(a, c.orElse(false), c.isPresent() ? By.COUNCIL : By.NO_ONE));
        }
        return out;
    }

    /**
     * Rehearse a season in a rules simulation. Unrest reads one house-wide decision. An explicit refusal
     * vetoes a competing grant. Explicit marriage choices precede advice. Only a player can press a claim.
     */
    public static List<PlayerOrder> orders(Docket d, List<Seat> seats, List<Ruling> rulings, Set<TraitTag> ruler,
                                           Tuning t) {
        List<Answer> answers = answers(d, seats, rulings, ruler, t);
        List<PlayerOrder> out = new ArrayList<>();
        List<Answer> demands = answers.stream().filter(a -> a.ask() instanceof Ask.Demand).toList();
        boolean refused = demands.stream().anyMatch(a -> a.by() == By.PLAYERS && !a.yes());
        if (!refused) {
            first(demands, Ask.Demand.class).ifPresent(dm -> out.add(new PlayerOrder(d.house(), PlayerOrder.Kind.GRANT,
                    dm.faction().liege().id().v())));
            if (demands.isEmpty() && !keeps(leanings(Office.STEWARD, seats, ruler))) {
                out.add(new PlayerOrder(d.house(), PlayerOrder.Kind.GRANT, 0));
            }
        }
        first(answers, Ask.Match.class).ifPresent(m ->
                out.add(new PlayerOrder(d.house(), PlayerOrder.Kind.MARRY, m.match().with().id().v())));
        answers.stream().filter(a -> a.yes() && a.by() == By.PLAYERS && a.ask() instanceof Ask.Press).findFirst()
                .map(a -> ((Ask.Press) a.ask()).press().claim().on().v())
                .ifPresent(on -> out.add(new PlayerOrder(d.house(), PlayerOrder.Kind.DECLARE, on)));
        return out;
    }

    /** The same, for a house in the records: its ruler's leanings fill the empty seats. */
    public static List<PlayerOrder> orders(Index ix, Docket d, List<Seat> seats, List<Ruling> rulings) {
        Set<TraitTag> ruler = ix.ruler(d.house()).map(Person::traits).orElse(Set.of());
        return orders(d, seats, rulings, ruler, ix.c.tuning());
    }

    /** A deed's id for an order of this season: the same order sent twice counts once. */
    public static String deed(int turn, PlayerOrder o) {
        return "court:" + o.house().v() + ":" + turn + ":" + o.kind().name() + ":" + o.target();
    }

    /** The leanings that answer for an office: its seat's, else the ruler's. */
    static Set<TraitTag> leanings(Office o, List<Seat> seats, Set<TraitTag> ruler) {
        for (Seat s : seats) if (s.office() == o) return s.leanings();
        return ruler;
    }

    /** A steward who keeps the tithe: the proud and the greedy. */
    private static boolean keeps(Set<TraitTag> leanings) {
        return leanings.contains(TraitTag.PROUD) || leanings.contains(TraitTag.GREEDY);
    }

    /** The first ask of a kind answered yes, players' answers first. */
    private static <A extends Ask> Optional<A> first(List<Answer> answers, Class<A> kind) {
        for (By by : List.of(By.PLAYERS, By.COUNCIL)) {
            for (Answer a : answers) {
                if (a.yes() && a.by() == by && kind.isInstance(a.ask())) return Optional.of(kind.cast(a.ask()));
            }
        }
        return Optional.empty();
    }
}

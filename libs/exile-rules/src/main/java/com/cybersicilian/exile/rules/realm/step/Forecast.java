package com.cybersicilian.exile.rules.realm.step;

import com.cybersicilian.exile.rules.realm.calc.Index;
import com.cybersicilian.exile.rules.realm.model.Claim;
import com.cybersicilian.exile.rules.realm.model.Grudge;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.people.Culture;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * What the coming season's turn would weigh for a house, read before it runs: the faction its vassals would form, each
 * vassal's opinion after the drift and its reasons, the matches its heirs could make, and the claims it could press.
 * The court reads it ({@code realm.court}, docs/realms.md R8, #1441) to set a player house's orders. Every rule here
 * is the step's own (Unrest, Opinion, Matchmaking, Wars), so nothing keeps a second copy; it changes no state.
 *
 * <p>It reads the state the turn starts from, so it can miss what the season's earlier steps change: a death in
 * VITALS, a grudge a found plot swears in PLOTS. A forecast is what a court is told, not what will be.
 */
public final class Forecast {
    private Forecast() {
    }

    /** Vassals who would press a demand on {@code liege}: what unites them, their strength and the liege's own. */
    public record Faction(Holding liege, Grudge.Tag grievance, List<Holding> members, long power, long own) {
        public Faction {
            members = List.copyOf(members);
        }
    }

    /**
     * A vassal's opinion of its liege after this season's drift, the seasons in a row it will have been at or below the
     * revolt line ({@code Tuning.lowOpinion}; two make a revolt possible), and why, term by term (zero terms left out).
     */
    public record Mood(Holding vassal, Holding liege, int opinion, int lowSeasons, Map<Regard, Integer> why) {
        public Mood {
            EnumMap<Regard, Integer> m = new EnumMap<>(Regard.class);
            m.putAll(why);
            why = Collections.unmodifiableMap(m);
        }
    }

    /** A match the rules would weigh for an heir, how well it sits, and each side's rank (0 none, 1 barony..3). */
    public record Match(Person heir, Person with, int score, int heirRank, int withRank) {
    }

    /** A claim the house could press by war this season, the house whose realm holds it, and both realms' strength. */
    public record Press(Claim claim, HouseId holder, long ours, long theirs) {
    }

    /** The faction that would form against {@code liege} this season, found as Unrest finds it, on drifted opinions. */
    public static Optional<Faction> faction(Index ix, Holding liege) {
        Optional<HouseId> lh = ix.houseOf(liege);
        if (lh.isEmpty()) return Optional.empty();
        List<Holding> vassals = new ArrayList<>();
        for (Holding v : ix.vassals(liege)) {
            if (v.holder().isEmpty() || v.holder().equals(liege.holder())) continue;
            vassals.add(v.withDrift(Opinion.drifted(ix, v, liege), v.lowSeasons(), v.outgrowSeasons()));
        }
        Unrest.Faction f = Unrest.faction(ix, vassals, lh.get());
        if (f.members().size() < 2) return Optional.empty();
        long power = f.members().stream().mapToLong(ix::power).sum();
        long own = Math.max(1, ix.own(liege));
        if (power * 2 < own) return Optional.empty();
        return Optional.of(new Faction(liege, f.grievance(), f.members(), power, own));
    }

    /** Whether a liege grants a faction's demand, by the rule NPC rulers use (Unrest). */
    public static boolean grants(long power, long own, boolean proud) {
        return Unrest.grants(power, own, proud);
    }

    /** The vassal's mood this season; empty when it has no liege to drift on (none, or one it holds itself). */
    public static Optional<Mood> mood(Index ix, Holding vassal) {
        Holding l = Opinion.heeds(ix, vassal);
        if (l == null) return Optional.empty();
        int o = Opinion.drifted(ix, vassal, l);
        int low = o <= ix.c.tuning().lowOpinion() ? vassal.lowSeasons() + 1 : 0;
        Map<Regard, Integer> why = new EnumMap<>(Regard.class);
        Opinion.terms(ix, vassal, l).forEach((k, n) -> {
            if (n != 0 || k == Regard.BASELINE) why.put(k, n);
        });
        return Optional.of(new Mood(vassal, l, o, low, why));
    }

    /**
     * Each heir of {@code house} free to wed with its best {@code most} matches, best first: the candidates and the
     * score Matchmaking would weigh (it weds unasked at {@code Tuning.marryScore} or better).
     */
    public static List<Match> matches(Index ix, HouseId house, int most) {
        List<Person> free = ix.s.people().stream().filter(p -> Matchmaking.single(ix, p)).toList();
        Comparator<Match> best = Comparator.comparingInt((Match m) -> -m.score())
                .thenComparing(m -> m.heir().id()).thenComparing(m -> m.with().id());
        List<Match> out = new ArrayList<>();
        Culture ca = ix.cultureOf(house);
        // MARRY names the other person only. Use the turn's first eligible seeker for that spouse.
        var offered = new java.util.HashSet<com.cybersicilian.exile.rules.realm.model.Ids.PersonId>();
        var seekers = free.stream().filter(p -> p.house().equals(house) && (Matchmaking.heir(ix, p) || ix.seated(p.id())))
                .sorted(Comparator.comparing((Person p) -> -Matchmaking.rank(ix, p)).thenComparing(Person::id)).toList();
        for (Person a : seekers) {
            List<Match> mine = new ArrayList<>();
            for (Person b : free) {
                if (b.house().equals(house) || !Matchmaking.suits(ix, ca, a, b) || !offered.add(b.id())) continue;
                mine.add(new Match(a, b, Matchmaking.score(ix, a, b), Matchmaking.rank(ix, a), Matchmaking.rank(ix, b)));
            }
            mine.sort(best);
            out.addAll(mine.subList(0, Math.clamp(most, 0, mine.size())));
        }
        out.sort(best);
        return List.copyOf(out);
    }

    /**
     * The claims {@code house} could press by war: its people go to war at all, it is not already at war, and the
     * claimed holding's realm is another house's that is neither its ally nor under truce with it.
     */
    public static List<Press> pressable(Index ix, HouseId house) {
        Optional<Holding> realm = ix.realm(house);
        Culture cu = ix.cultureOf(house);
        if (realm.isEmpty() || !cu.landed() || cu.aggression() <= 0 || ix.rel().warOf(house).isPresent()) {
            return List.of();
        }
        long ours = ix.power(realm.get());
        List<Press> out = new ArrayList<>();
        for (Claim c : ix.s.claims()) {
            Holding on = c.house().equals(house) ? ix.holding(c.on()) : null;
            if (on == null) continue;
            Optional<HouseId> d = ix.houseOf(ix.top(on));
            if (d.isEmpty() || !Wars.open(ix.rel(), house, d.get())) continue;
            out.add(new Press(c, d.get(), ours, ix.realm(d.get()).map(ix::power).orElse(0L)));
        }
        return out;
    }
}

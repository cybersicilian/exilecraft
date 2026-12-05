package com.cybersicilian.exile.rules.realm;

import com.cybersicilian.exile.rules.realm.event.Cause;
import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.ArtifactMoved;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.PersonDied;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.PlotAbandoned;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.PlotFound;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.PlotHatched;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.PlotSigned;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.PlotStruck;
import com.cybersicilian.exile.rules.realm.history.History;
import com.cybersicilian.exile.rules.realm.model.Grudge;
import com.cybersicilian.exile.rules.realm.model.House;
import com.cybersicilian.exile.rules.realm.model.Ids.GrudgeId;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import com.cybersicilian.exile.rules.realm.model.Ids.PlotId;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.model.Plot;
import com.cybersicilian.exile.rules.realm.model.RealmState;
import com.cybersicilian.exile.rules.realm.people.TraitTag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * #1697: plots in the realm rules. Over seeded three-century histories figures hatch plots from grudges, claims and
 * heirlooms; plots are found or strike, and a strike is a murder or a theft the realm already knows how to tell. A
 * plot on a player's house always signs at least a season before it strikes, and the realm never kills on one.
 */
class RealmPlotsTest {
    private static final long[] SEEDS = {7, 11, 2027, 3, 42};
    private static final int YEARS = 300;
    private static final int LANDS = 40;

    @Test
    void figuresPlotAndTheirPlotsAreFoundOrStrike() {
        Map<String, Integer> total = new TreeMap<>();
        for (long seed : SEEDS) {
            RealmFixture.Setup f = RealmFixture.setup(seed, LANDS);
            List<RealmEvent> all = new ArrayList<>();
            History.run(f.genesis(), f.world(), f.config(), YEARS, (r, w) -> all.addAll(r.events()));
            Map<String, Integer> n = new TreeMap<>();
            Map<Long, Plot> plots = new HashMap<>();
            Map<Long, Long> struckBy = new HashMap<>();
            for (RealmEvent e : all) {
                switch (e) {
                    case PlotHatched h -> {
                        plots.put((long) h.plot().id().v(), h.plot());
                        n.merge("hatched " + h.plot().kind().name().toLowerCase() + " for "
                                + h.plot().motive().name().toLowerCase(), 1, Integer::sum);
                    }
                    case PlotFound fd -> n.merge("found by " + fd.how().name().toLowerCase(), 1, Integer::sum);
                    case PlotStruck s -> {
                        n.merge("struck", 1, Integer::sum);
                        struckBy.put(s.id(), (long) s.plot().v());
                    }
                    case PlotAbandoned a -> n.merge("abandoned", 1, Integer::sum);
                    case PersonDied d when d.death() == RealmEvent.Death.MURDER -> {
                        n.merge("murdered", 1, Integer::sum);
                        assertTrue(d.head().causes().stream().map(Cause::eventId).anyMatch(struckBy::containsKey),
                                "a murder cites the plot's strike");
                    }
                    case ArtifactMoved m when m.how() == RealmEvent.Loss.STOLEN -> {
                        n.merge("stolen", 1, Integer::sum);
                        assertTrue(m.head().causes().stream().map(Cause::eventId).anyMatch(struckBy::containsKey),
                                "a theft cites the plot's strike");
                    }
                    default -> { }
                }
            }
            System.out.println("seed " + seed + ": " + n);
            if (seed == 2027) print(all, plots);
            n.forEach((k, v) -> total.merge(k, v, Integer::sum));
        }
        System.out.println("all seeds: " + total);
        int hatched = total.entrySet().stream().filter(e -> e.getKey().startsWith("hatched"))
                .mapToInt(Map.Entry::getValue).sum();
        int found = total.entrySet().stream().filter(e -> e.getKey().startsWith("found"))
                .mapToInt(Map.Entry::getValue).sum();
        assertTrue(hatched >= 25, "few plots: " + total);
        assertTrue(found >= 5, "few found: " + total);
        assertTrue(total.getOrDefault("murdered", 0) >= 3, "few murders: " + total);
        assertTrue(total.getOrDefault("struck", 0) >= 5, "few strikes: " + total);
    }

    private static void print(List<RealmEvent> all, Map<Long, Plot> plots) {
        int shown = 0;
        for (RealmEvent e : all) {
            if (!(e instanceof PlotHatched h) || shown++ >= 8) continue;
            Plot p = h.plot();
            String end = all.stream().filter(x -> x.turn() >= p.startTurn() && (x instanceof PlotFound pf
                            && pf.plot().equals(p.id()) || x instanceof PlotStruck ps && ps.plot().equals(p.id())
                            || x instanceof PlotAbandoned pa && pa.plot().equals(p.id())))
                    .findFirst().map(x -> x.getClass().getSimpleName() + " at turn " + x.turn()).orElse("still afoot");
            System.out.println("  turn " + p.startTurn() + ": person " + p.plotter().v() + " plots " + p.kind()
                    + " by " + p.method() + " (" + p.motive() + ") on house " + p.against().v()
                    + p.victim().map(v -> ", victim " + v.v()).orElse("") + ": " + end);
        }
    }

    @Test
    void aPlotOnAPlayersHouseSignsASeasonBeforeItStrikes() {
        RealmFixture.Setup f = RealmFixture.setup(2027, LANDS);
        History.Outcome end = History.run(f.genesis(), f.world(), f.config(), 100, (r, w) -> { });
        RealmState s = end.state();
        HouseId player = s.houses().stream().filter(House::living)
                .filter(h -> s.people().stream().anyMatch(p -> p.alive() && p.house().equals(h.id())))
                .map(House::id).findFirst().orElseThrow();
        RealmState t = grudgesAgainst(s, player);
        List<RealmEvent> all = new ArrayList<>();
        History.run(t, end.world(), f.config(), 10, (r, w) -> all.addAll(r.events()));

        Map<Integer, Integer> signed = new HashMap<>();
        Map<Integer, Plot> onPlayer = new HashMap<>();
        t.plots().stream().filter(p -> p.against().equals(player)).forEach(p -> onPlayer.put(p.id().v(), p));
        int struck = 0;
        for (RealmEvent e : all) {
            if (e instanceof PlotHatched h && h.plot().against().equals(player)) {
                onPlayer.put(h.plot().id().v(), h.plot());
            }
            if (e instanceof PlotSigned g) signed.put(g.plot().v(), g.turn());
            if (e instanceof PlotStruck st && onPlayer.containsKey(st.plot().v())) {
                Integer sign = signed.get(st.plot().v());
                assertTrue(sign != null && sign < st.turn(), "a strike on a player with no sign a season ahead");
                struck++;
            }
            if (e instanceof PersonDied d && d.death() == RealmEvent.Death.MURDER) {
                Person p = t.people().stream().filter(x -> x.id().equals(d.person())).findFirst().orElse(null);
                assertTrue(p == null || !p.house().equals(player), "the realm murdered a player's kin");
            }
        }
        System.out.println("plots on the player's house: " + onPlayer.size() + ", signed " + signed.size()
                + ", struck " + struck);
        assertTrue(onPlayer.size() >= 2, "no plots on the player");
        assertTrue(struck >= 1, "no strike on the player");
    }

    /** The same realm with {@code player}'s house a player's, every other house hot against it with a plot on it
     * already under way, and everyone cruel. */
    private static RealmState grudgesAgainst(RealmState s, HouseId player) {
        List<House> houses = s.houses().stream().map(h -> h.id().equals(player)
                ? new House(h.id(), h.culture(), h.nameKey(), h.bannerSeed(), true, h.foundedTurn(), h.endedTurn())
                : h).toList();
        List<Person> people = s.people().stream().map(p -> {
            EnumSet<TraitTag> tr = p.traits().isEmpty() ? EnumSet.noneOf(TraitTag.class) : EnumSet.copyOf(p.traits());
            tr.remove(TraitTag.JUST);
            tr.add(TraitTag.CRUEL);
            return new Person(p.id(), p.house(), p.given(), p.ordinal(), p.bornTurn(), p.diedTurn(), p.sex(),
                    p.mother(), p.father(), p.spouse(), tr, p.deeds(), p.epithetKey());
        }).toList();
        List<Grudge> grudges = new ArrayList<>(s.grudges());
        List<Plot> plots = new ArrayList<>(s.plots());
        Optional<PersonId> victim = s.people().stream().filter(p -> p.alive() && p.house().equals(player))
                .map(Person::id).findFirst();
        Plot.Method[] ways = Plot.Method.values();
        int next = s.nextId();
        for (House h : houses) {
            if (!h.living() || h.id().equals(player)) continue;
            grudges.add(new Grudge(new GrudgeId(next++), h.id(), player, Grudge.Tag.KIN_SLAIN, 95, Optional.empty(),
                    s.turn(), Cause.GENESIS));
            Optional<Person> plotter = s.people().stream().filter(p -> p.alive() && p.house().equals(h.id()))
                    .findFirst();
            if (plotter.isEmpty()) continue;
            plots.add(new Plot(new PlotId(next++), Plot.Kind.MURDER, ways[plots.size() % 3], Plot.Motive.GRUDGE,
                    plotter.get().id(), h.id(), player, victim, Optional.empty(), s.turn(),
                    s.turn() + 1 + plots.size() % 3, Optional.empty(), 0, 0, Cause.GENESIS));
        }
        return new RealmState(s.version(), s.turn(), next, s.holdings(), houses, people, s.lineages(), s.claims(),
                grudges, s.wars(), s.pacts(), s.pending(), s.artifacts(), s.sites(), s.beasts(), plots,
                s.deJure()).checkSorted();
    }

    @Test
    void theSameSeedPlotsTheSameWay() {
        RealmFixture.Setup f = RealmFixture.setup(11, LANDS);
        List<RealmEvent> a = new ArrayList<>();
        List<RealmEvent> b = new ArrayList<>();
        History.run(f.genesis(), f.world(), f.config(), 120, (r, w) -> a.addAll(r.events()));
        History.run(f.genesis(), f.world(), f.config(), 120, (r, w) -> b.addAll(r.events()));
        assertEquals(a, b);
    }
}

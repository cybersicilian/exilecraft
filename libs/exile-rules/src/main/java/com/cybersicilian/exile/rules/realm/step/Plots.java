package com.cybersicilian.exile.rules.realm.step;

import com.cybersicilian.exile.rules.realm.calc.Index;
import com.cybersicilian.exile.rules.realm.event.Cause;
import com.cybersicilian.exile.rules.realm.event.Head;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.ArtifactMoved;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.Death;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.HouseJoined;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.Loss;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.PersonDied;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.PlotAbandoned;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.PlotFound;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.PlotHatched;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.PlotSigned;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.PlotStruck;
import com.cybersicilian.exile.rules.realm.model.Artifact;
import com.cybersicilian.exile.rules.realm.model.Claim;
import com.cybersicilian.exile.rules.realm.model.Grudge;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.House;
import com.cybersicilian.exile.rules.realm.model.Ids.ArtifactId;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import com.cybersicilian.exile.rules.realm.model.Ids.PlotId;
import com.cybersicilian.exile.rules.realm.model.Pact;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.model.Plot;
import com.cybersicilian.exile.rules.realm.people.TraitTag;

import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Step 1b: plots (realms.md R1b, docs/exile-ai.md § Events, #1697), right after the season's deaths and before
 * succession, so a murdered lord's titles pass the same season and the lord lies in the house's tomb. A ruler whose
 * traits lean to it (the crafty, the cruel, the ambitious; never readily the just) and who has a motive the ledger
 * holds hatches a plot: murder for a
 * hot grudge (the cruel or crafty) or for a claim on another's title (the ambitious), theft of an heirloom their
 * house's forebear made (the crafty or greedy). Each season a plot may be found ({@link #FIND_PERMILLE}); ripe, it
 * strikes and succeeds at {@link #STRIKE_PERMILLE}, else the plotter is caught. Found, the wronged house swears a
 * grudge. A plot that struck unseen stays a secret while its plotter lives, and may still come out
 * ({@link #SECRET_PERMILLE}). A plot on a player's house signs first, at least a season before it may strike, and its
 * strike is the play side's to stage.
 */
final class Plots {
    /** Chance a season, per point of lean, that a ruler with a motive hatches a plot, permille. */
    static final int HATCH_PERMILLE = 5;
    /** Chance a season that a plot in the making comes to light, permille. */
    static final int FIND_PERMILLE = 40;
    /** Chance a season that a secret (a plot that struck unseen) comes to light, permille. */
    static final int SECRET_PERMILLE = 12;
    /** Chance a ripe plot on a figure succeeds, permille; failing, the plotter is caught. */
    static final int STRIKE_PERMILLE = 700;
    /** A grudge must run this hot to be worth a murder. */
    static final int GRUDGE_HEAT = 30;
    /** Seasons from hatching to ripeness: the least, and the spread above it. */
    static final int RIPE_MIN = 4;
    static final int RIPE_SPREAD = 8;
    /** Lands per plot in the making at once. */
    static final int LANDS_PER_PLOT = 8;

    private Plots() {
    }

    static void run(Ctx x) {
        Set<Integer> busy = new HashSet<>();
        Set<String> marked = new HashSet<>();
        int making = 0;
        for (Plot p : x.ix.s.plots()) {
            boolean goes = advance(x, p);
            if (goes && !p.struck()) {
                busy.add(p.plotter().v());
                marked.add(mark(p));
                making++;
            }
        }
        hatch(x, busy, marked, making);
    }

    // --- plots under way ---

    /** Moves one plot on a season; true when it is still under way afterwards. */
    private static boolean advance(Ctx x, Plot p) {
        Index ix = x.ix;
        Person plotter = ix.person(p.plotter());
        long id = p.id().v();
        if (plotter == null || !plotter.alive() || (!p.struck() && gone(ix, p))) {
            x.emit(new PlotAbandoned(x.head(0, home(ix, p.against()), List.of(p.cause()), p.plotter().v()), p.id()));
            return false;
        }
        if (p.struck()) {
            if (x.roll(id, 2) * 1000 < SECRET_PERMILLE) found(x, p, exposure(x, id));
            return true;
        }
        if (x.roll(id, 3) * 1000 < find(ix, p, plotter)) {
            found(x, p, exposure(x, id));
            return false;
        }
        if (ix.house(p.against()).player()) {
            if (!p.signed()) {
                if (x.turn >= p.ripeTurn() - 1) sign(x, p);
            } else if (x.turn >= p.ripeTurn() && p.signTurn() < x.turn) {
                x.emit(new PlotStruck(x.head(0, home(ix, p.against()), List.of(p.cause()), p.plotter().v(),
                        p.against().v()), p.id()));
                return false;
            }
            return true;
        }
        if (x.turn < p.ripeTurn()) return true;
        strike(x, p, plotter);
        return false;
    }

    /**
     * Whether there is nothing left to strike at: the victim dead, the house ended, the heirloom moved on, the heir
     * gone from the house.
     */
    private static boolean gone(Index ix, Plot p) {
        House against = ix.house(p.against());
        if (against == null || !against.living()) return true;
        if (p.kind() == Plot.Kind.ABDUCT) {
            return p.victim().map(ix::person).filter(Person::alive).filter(v -> v.house().equals(p.against()))
                    .isEmpty();
        }
        if (p.kind() == Plot.Kind.THEFT) {
            return p.prize().map(a -> ix.s.artifacts().stream().filter(r -> r.id().equals(a)).findFirst()
                    .flatMap(Artifact::holder).filter(p.against()::equals).isEmpty()).orElse(true);
        }
        if (against.player()) return false;
        return p.victim().map(v -> ix.person(v) == null || !ix.person(v).alive()).orElse(true);
    }

    private static int find(Index ix, Plot p, Person plotter) {
        int f = FIND_PERMILLE;
        if (plotter.has(TraitTag.CRAFTY)) f -= 25;
        Optional<Person> watch = ix.ruler(p.against());
        if (watch.map(r -> r.has(TraitTag.CRAFTY) || r.has(TraitTag.JUST)).orElse(false)) f += 25;
        return f;
    }

    private static Plot.Exposure exposure(Ctx x, long id) {
        Plot.Exposure[] ways = {Plot.Exposure.RUMOUR, Plot.Exposure.LETTER_TAKEN, Plot.Exposure.CONFESSION};
        return ways[x.pick(id, 4, ways.length)];
    }

    /**
     * A plot comes to light: told, and the wronged house swears a grudge against the plotter's: kin slain for a murder
     * done, betrayal (hotter, naming the heir) for an abduction done, betrayal otherwise.
     */
    static void found(Ctx x, Plot p, Plot.Exposure how) {
        Index ix = x.ix;
        LandId where = home(ix, p.against());
        PlotFound f = x.emit(new PlotFound(x.head(40, where, List.of(p.cause()), p.plotter().v(), p.against().v()),
                p.id(), how));
        if (!ix.house(p.against()).living() || p.against().equals(p.house())) return;
        boolean blood = p.kind() == Plot.Kind.MURDER && p.struck();
        boolean taken = p.kind() == Plot.Kind.ABDUCT && p.struck();
        x.grudge(p.against(), p.house(), blood ? Grudge.Tag.KIN_SLAIN : Grudge.Tag.BETRAYED, blood || taken ? 80 : 60,
                blood || taken ? p.victim() : Optional.empty(), f.cause(), where);
    }

    /** The sign before a strike on a player's house: a friend's letter where a friendly house stands near. */
    private static void sign(Ctx x, Plot p) {
        boolean friend = x.ix.s.pacts().stream().anyMatch(pa -> pa.kind() == Pact.Kind.ALLIANCE
                && (pa.a().equals(p.against()) || pa.b().equals(p.against()))
                && !pa.a().equals(p.house()) && !pa.b().equals(p.house()));
        x.emit(new PlotSigned(x.head(0, home(x.ix, p.against()), List.of(p.cause()), p.against().v()), p.id(),
                Plot.signFor(p.method(), friend)));
    }

    /**
     * A ripe plot on a figure: done (a murder, a theft, an heir taken into the plotter's house) or the plotter caught.
     */
    private static void strike(Ctx x, Plot p, Person plotter) {
        Index ix = x.ix;
        int odds = STRIKE_PERMILLE + (plotter.has(TraitTag.CRAFTY) ? 100 : 0)
                - (ix.ruler(p.against()).map(r -> r.has(TraitTag.CRAFTY)).orElse(false) ? 100 : 0);
        if (x.roll(p.id().v(), 5) * 1000 >= odds) {
            found(x, p, Plot.Exposure.CAUGHT);
            return;
        }
        LandId where = home(ix, p.against());
        PlotStruck st = x.emit(new PlotStruck(x.head(0, where, List.of(p.cause()), p.plotter().v(),
                p.against().v()), p.id()));
        List<Cause> why = List.of(st.cause());
        if (p.kind() == Plot.Kind.MURDER) {
            Person v = ix.person(p.victim().orElseThrow());
            boolean holds = !ix.heldBy(v.id()).isEmpty();
            Head h = x.head(holds ? 40 : 20, home(ix, v.house()), why, v.id().v(), v.house().v());
            x.emit(new PersonDied(holds ? Vitals.crypt(x, v.house(), h) : Vitals.lodged(ix, v.house(), h), v.id(),
                    Death.MURDER));
        } else if (p.kind() == Plot.Kind.ABDUCT) {
            Person v = ix.person(p.victim().orElseThrow());
            x.emit(new HouseJoined(x.head(30, where, why, v.id().v(), p.against().v(), p.house().v()), v.id(),
                    p.against(), p.house()));
        } else {
            x.emit(new ArtifactMoved(x.head(30, where, why, p.prize().orElseThrow().v(), p.against().v()),
                    p.prize().orElseThrow(), Optional.of(p.house()), Optional.empty(), Loss.STOLEN));
        }
    }

    // --- new plots ---

    private record Design(Plot.Kind kind, Plot.Motive motive, HouseId against, Optional<PersonId> victim,
                          Optional<ArtifactId> prize, Cause cause) {
    }

    private static void hatch(Ctx x, Set<Integer> busy, Set<String> marked, int making) {
        Index ix = x.ix;
        int cap = Math.max(2, ix.w.lands().size() / LANDS_PER_PLOT);
        Map<Integer, HouseId> makers = makers(ix);
        for (House h : ix.s.houses()) {
            if (making >= cap) return;
            if (!h.living() || h.player()) continue;
            Optional<Person> r = ix.ruler(h.id()).filter(p -> p.alive() && ix.adult(p) && !busy.contains(p.id().v()));
            if (r.isEmpty()) continue;
            Person p = r.get();
            int lean = lean(p);
            if (lean <= 0) continue;
            Optional<Design> d = design(ix, p, h.id(), makers, marked);
            if (d.isEmpty() || x.roll(p.id().v(), 1) * 1000 >= HATCH_PERMILLE * lean) continue;
            Design g = d.get();
            boolean player = ix.house(g.against()).player();
            int ripe = x.turn + RIPE_MIN + x.pick(p.id().v(), 6, RIPE_SPREAD) + (player ? 1 : 0);
            Plot.Method m = g.kind() == Plot.Kind.THEFT ? Plot.Method.HAND
                    : p.has(TraitTag.CRAFTY) ? Plot.Method.POISON : p.has(TraitTag.CRUEL) ? Plot.Method.KNIFE
                    : Plot.Method.BLADES;
            Plot plot = new Plot(new PlotId(x.newId()), g.kind(), m, g.motive(), p.id(), h.id(), g.against(),
                    g.victim(), g.prize(), x.turn, ripe, Optional.empty(), 0, 0, g.cause());
            x.emit(new PlotHatched(x.head(0, home(ix, g.against()), List.of(g.cause()), p.id().v(),
                    g.against().v()), plot));
            busy.add(p.id().v());
            marked.add(mark(plot));
            making++;
        }
    }

    /** How far a ruler's traits lean to plotting: the crafty and cruel most, the ambitious and greedy less. */
    static int lean(Person p) {
        int l = 0;
        if (p.has(TraitTag.CRAFTY)) l += 3;
        if (p.has(TraitTag.CRUEL)) l += 3;
        if (p.has(TraitTag.AMBITIOUS)) l += 2;
        if (p.has(TraitTag.GREEDY)) l += 1;
        if (p.has(TraitTag.JUST)) l -= 3;
        if (p.has(TraitTag.PIOUS)) l -= 1;
        return l;
    }

    /** The plotter's motive, the strongest first: a hot grudge, a claim on another's title, a forebear's heirloom. */
    private static Optional<Design> design(Index ix, Person p, HouseId mine, Map<Integer, HouseId> makers,
                                           Set<String> marked) {
        if (p.has(TraitTag.CRUEL) || p.has(TraitTag.CRAFTY)) {
            Optional<Grudge> hot = ix.s.grudges().stream()
                    .filter(g -> g.holder().equals(mine) && !g.against().equals(mine) && g.heat() >= GRUDGE_HEAT)
                    .filter(g -> ix.house(g.against()) != null && ix.house(g.against()).living())
                    .max(Comparator.comparingInt(Grudge::heat).thenComparing(g -> -g.id().v()));
            if (hot.isPresent()) {
                Grudge g = hot.get();
                Optional<PersonId> v = ix.ruler(g.against()).filter(Person::alive).map(Person::id);
                boolean player = ix.house(g.against()).player();
                if ((v.isPresent() || player) && !marked.contains(victimMark(g.against(), v))) {
                    return Optional.of(new Design(Plot.Kind.MURDER, Plot.Motive.GRUDGE, g.against(), v,
                            Optional.empty(), g.cause()));
                }
            }
        }
        // A claim alone makes a usurper (#1702); murder for it takes a ruthless streak besides.
        if (p.has(TraitTag.AMBITIOUS) && (p.has(TraitTag.CRUEL) || p.has(TraitTag.CRAFTY))) {
            for (Claim c : ix.s.claims()) {
                if (!c.house().equals(mine)) continue;
                Holding on = ix.holding(c.on());
                if (on == null || on.holder().isEmpty()) continue;
                Person holder = ix.person(on.holder().get());
                if (holder == null || !holder.alive() || holder.house().equals(mine)
                        || ix.house(holder.house()).player()) continue;
                Optional<PersonId> v = Optional.of(holder.id());
                if (marked.contains(victimMark(holder.house(), v))) continue;
                return Optional.of(new Design(Plot.Kind.MURDER, Plot.Motive.CLAIM, holder.house(), v,
                        Optional.empty(), c.cause()));
            }
        }
        if (p.has(TraitTag.CRAFTY) || p.has(TraitTag.GREEDY)) {
            for (Artifact a : ix.s.artifacts()) {
                if (!mine.equals(makers.get(a.maker().v())) || a.holder().isEmpty() || a.holder().get().equals(mine)
                        || marked.contains("prize:" + a.id().v())) continue;
                House holder = ix.house(a.holder().get());
                if (holder == null || !holder.living()) continue;
                return Optional.of(new Design(Plot.Kind.THEFT, Plot.Motive.HEIRLOOM, holder.id(), Optional.empty(),
                        Optional.of(a.id()), a.life().isEmpty() ? Cause.GENESIS : a.life().get(0)));
            }
        }
        return Optional.empty();
    }

    /** Each maker's house, living or folded into a lineage. */
    private static Map<Integer, HouseId> makers(Index ix) {
        Map<Integer, HouseId> m = new HashMap<>();
        ix.s.lineages().forEach(l -> m.put(l.id().v(), l.house()));
        ix.s.people().forEach(p -> m.put(p.id().v(), p.house()));
        return m;
    }

    /** One plot per victim (or per player's house) and per prize at a time. */
    private static String mark(Plot p) {
        return p.kind() == Plot.Kind.THEFT ? "prize:" + p.prize().map(a -> a.v()).orElse(-1)
                : victimMark(p.against(), p.victim());
    }

    private static String victimMark(HouseId against, Optional<PersonId> v) {
        return v.map(x -> "victim:" + x.v()).orElse("house:" + against.v());
    }

    static LandId home(Index ix, HouseId h) {
        return ix.realm(h).map(ix::seat).orElse(LandId.NONE);
    }
}

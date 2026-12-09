package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.realm.calc.Dice;
import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.PlotAbandoned;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.PlotFound;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.PlotHatched;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.PlotSigned;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.PlotStruck;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.model.Plot;
import com.cybersicilian.exile.rules.realm.model.Plot.Method;
import com.cybersicilian.exile.rules.realm.people.TraitTag;
import com.cybersicilian.exile.rules.story.Happening.Kind;
import com.cybersicilian.exile.rules.story.Objective.Carry;
import com.cybersicilian.exile.rules.story.Reply.Does;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * What a player's rivals do (docs/exile-ai.md § Events, Plots on players): one move a season each, by their traits. The
 * just and the pious ask for a duel and do nothing in the dark; others slander or bid against a title; the cruel, and
 * any nemesis, send blades, poison or a knife. No one does the same thing twice in a year. A strike never comes without its sign a season before, and an answer to
 * the sign that ends the scheme (exposed, paid, faced) ends it. Plots the realm hatched on the player's house
 * (#1697) come the same way.
 */
final class Rivalries {
    private static final int SALT = 9401;
    /** Chance a season that a rival, and a nemesis, makes a move. */
    private static final double RIVAL = 0.5, NEMESIS = 0.75;
    /** Seasons a plot's sign waits to be told before it is old news. */
    private static final int OLD = 8;

    private Rivalries() {
    }

    static void find(Circle c, Diary d, List<Happening> out) {
        Set<String> struck = plots(c, d, out);
        for (Diary.Signed s : d.signed()) strike(c, s, struck, out);
        for (Person p : c.rivals()) {
            if (!d.moved(p.id(), c.turn()) && d.standing(p.id()).isEmpty()) move(c, d, p, out);
        }
    }

    // --- the realm's plots on the player's house ---

    /** Signs of plots on the player's house; answers the ids of those the realm has said strike. */
    private static Set<String> plots(Circle c, Diary d, List<Happening> out) {
        Set<String> struck = new HashSet<>();
        if (c.house().isEmpty()) return struck;
        Map<Integer, Plot> hatched = new HashMap<>();
        Map<Integer, PlotSigned> signs = new HashMap<>();
        for (RealmEvent e : c.w().history()) {
            switch (e) {
                case PlotHatched h when h.plot().against().equals(c.house().get()) ->
                        hatched.put(h.plot().id().v(), h.plot());
                case PlotSigned s when s.turn() >= c.turn() - OLD -> signs.put(s.plot().v(), s);
                case PlotStruck s -> struck.add(plotId(s.plot().v()));
                case PlotFound f -> signs.remove(f.plot().v());
                case PlotAbandoned a -> signs.remove(a.plot().v());
                default -> { }
            }
        }
        signs.forEach((id, s) -> {
            Plot p = hatched.get(id);
            if (p == null || !c.w().alive(p.plotter())) return;
            Scheme x = new Scheme(plotId(id), p.plotter(), p.method(), s.sign());
            sign(c, x, new Fact.Told(s.id()), out);
        });
        return struck;
    }

    private static String plotId(int id) { return "plot:" + id; }

    // --- a rival's own moves ---

    private static void move(Circle c, Diary d, Person p, List<Happening> out) {
        long salt = c.salt(p.id().v());
        boolean nemesis = c.tie(p.id()).orElseThrow().kind() == Bond.Kind.NEMESIS;
        if (Dice.roll(c.w().c.seed(), c.turn(), SALT, salt, 1) >= (nemesis ? NEMESIS : RIVAL)) return;
        boolean fair = p.has(TraitTag.JUST) || p.has(TraitTag.PIOUS);
        Optional<HouseId> ear = ear(c, p);
        Optional<Ref.HouseRef> title = title(c, p);
        List<Kind> can = new ArrayList<>();
        if (!fair && ear.isPresent()) can.add(Kind.SLANDER);
        if (title.isPresent() && (p.has(TraitTag.AMBITIOUS) || p.has(TraitTag.GREEDY) || p.has(TraitTag.PROUD))) {
            can.add(Kind.BID);
        }
        if (fair || p.has(TraitTag.PROUD)) can.add(Kind.CHALLENGE);
        if (!fair && (nemesis || p.has(TraitTag.CRUEL))) {
            can.add(Kind.SIGN);
            if (nemesis) can.add(Kind.SIGN);
        }
        if (can.isEmpty()) can.add(Kind.CHALLENGE);
        can.removeIf(k -> d.stale(p.id(), k, c.turn()));
        if (can.isEmpty()) return;
        switch (can.get(Dice.pick(c.w().c.seed(), c.turn(), SALT, salt, 2, can.size()))) {
            case SLANDER -> slander(c, p, ear.orElseThrow(), out);
            case BID -> bid(c, p, title.orElseThrow(), out);
            case SIGN -> {
                Method m = p.has(TraitTag.CRAFTY) ? Method.POISON : p.has(TraitTag.CRUEL) ? Method.KNIFE : Method.BLADES;
                Scheme s = new Scheme("scheme:" + p.id().v() + ":" + c.turn(), p.id(), m,
                        Plot.signFor(m, !c.friends().isEmpty()));
                sign(c, s, new Fact.Tied(p.id()), out);
            }
            default -> challenge(c, p, new Fact.Tied(p.id()), season(c, p), out);
        }
    }

    private static String season(Circle c, Person p) { return p.id().v() + ":" + c.turn(); }

    /** Where they would be heard: the house of a friend, else the lord of the player's home; never their own. */
    private static Optional<HouseId> ear(Circle c, Person rival) {
        return c.near().stream().filter(h -> !h.equals(rival.house()) && c.w().ruler(h).filter(r -> !c.cold(r.id()))
                .isPresent()).findFirst();
    }

    private static Optional<Ref.HouseRef> title(Circle c, Person rival) {
        return c.titles().stream().map(Reward.Title::of).filter(r -> r instanceof Ref.HouseRef).map(r -> (Ref.HouseRef) r)
                .filter(h -> !h.id().equals(rival.house()) && c.w().ruler(h.id()).isPresent()).findFirst();
    }

    private static void slander(Circle c, Person p, HouseId ear, List<Happening> out) {
        PersonId lord = c.w().ruler(ear).orElseThrow().id();
        Page g = new Page(c, Kind.SLANDER, season(c, p), 55).cites(new Fact.Tied(p.id())).tied(lord)
                .cast(Role.TARGET, Ref.of(p.id())).cast(Role.WITNESS, Ref.of(lord));
        g.say(Does.CONFRONT, g.talk(p.id()), List.of(), List.of(), Page.risks(p.id()));
        g.say(Does.GO, g.talk(lord), List.of(), List.of());
        g.say(Does.DECLINE, Optional.empty(), List.of(), List.of(g.loss(ear)));
        out.add(g.done());
    }

    private static void bid(Circle c, Person p, Ref.HouseRef of, List<Happening> out) {
        PersonId lord = c.w().ruler(of.id()).orElseThrow().id();
        Page g = new Page(c, Kind.BID, season(c, p), 60).cites(new Fact.Tied(p.id())).tied(lord)
                .cast(Role.TARGET, Ref.of(p.id())).cast(Role.PATRON, Ref.of(lord));
        Optional<Ref.TownRef> seat = c.w().seatTown(of.id()).map(t -> Ref.of(t.id()));
        g.say(Does.CONFRONT, g.talk(p.id()), List.of(), List.of(), Page.risks(p.id()));
        if (seat.isPresent()) g.say(Does.SEND, g.escort(seat.get(), Carry.LEVY), List.of(), List.of(g.gain(of.id())));
        else g.say(Does.GO, g.talk(lord), List.of(), List.of(g.gain(of.id())));
        g.say(Does.DECLINE, Optional.empty(), List.of(), List.of(g.loss(of.id())));
        out.add(g.done());
    }

    /** A duel asked for, by a rival or by one who has heard the player's name ({@link Echoes}). */
    static void challenge(Circle c, Person p, Fact why, String id, List<Happening> out) {
        Page g = new Page(c, Kind.CHALLENGE, id, 55).cites(why).cast(Role.TARGET, Ref.of(p.id()))
                .cast(Role.PATRON, Ref.of(p.id()));
        g.say(Does.FIGHT, g.go(Verb.FIND, Ref.of(p.id())), List.of(), List.of(g.gain(p.house())));
        g.say(Does.SEND, g.deliver(p.id(), Carry.ENVOY_OFFER), List.of(), List.of());
        g.say(Does.DECLINE, Optional.empty(), List.of(), List.of(g.loss(p.house())));
        out.add(g.done());
    }

    // --- signs and strikes ---

    private static void sign(Circle c, Scheme s, Fact why, List<Happening> out) {
        Person plotter = c.w().person(s.plotter()).orElseThrow();
        Page g = new Page(c, Kind.SIGN, s.id(), 100).cites(why).tied(s.plotter()).of(s)
                .cast(Role.TARGET, Ref.of(s.plotter())).cast(Role.HOME, c.home());
        if (s.sign() == Plot.Sign.WARNING_LETTER) {
            c.friends().stream().filter(f -> !f.house().equals(plotter.house())).findFirst().or(() -> c.friends()
                    .stream().findFirst()).ifPresent(f -> g.cast(Role.WITNESS, Ref.of(f.id())).tied(f.id()));
        }
        if (c.home().isPresent()) g.say(Does.GUARD, g.go(Verb.DEFEND, c.home().get()), List.of(), List.of());
        else g.say(Does.FLEE);
        Optional<Person> judge = judge(c, plotter);
        judge.ifPresent(j -> g.say(Does.EXPOSE, g.deliver(j.id(), Carry.PROOF),
                List.of(Deed.of(Deed.Kind.BETRAYER_EXPOSED, Ref.of(plotter.house()), Ref.of(j.house()))),
                List.of(g.loss(plotter.house()))));
        if (plotter.has(TraitTag.GREEDY) || s.method() == Method.BLADES) {
            g.say(Does.PAY, g.deliver(s.plotter(), Carry.WEREGILD),
                    List.of(Deed.of(Deed.Kind.WEREGILD_PAID, Ref.of(s.plotter()))), List.of(g.gain(plotter.house())));
        } else {
            g.say(Does.CONFRONT, g.talk(s.plotter()), List.of(), List.of(), Page.risks(s.plotter()));
        }
        out.add(g.done());
    }

    /** Who will judge a plotter: the lord above them, else a friend who rules a house of their own. */
    private static Optional<Person> judge(Circle c, Person plotter) {
        return c.w().realm(plotter.house()).flatMap(r -> Hooks.liegeOf(c.w(), r))
                .filter(l -> !l.house().equals(plotter.house()) && !c.cold(l.id()))
                .or(() -> c.friends().stream().filter(f -> !f.house().equals(plotter.house())
                        && c.w().ruler(f.house()).filter(f::equals).isPresent()).findFirst());
    }

    /** Whether a signed scheme may still strike: its plotter lives and, unless it is the realm's plot, is a rival yet. */
    static boolean stands(Diary.Signed s, Circle c) {
        return s.turn() >= c.turn() - OLD && c.w().alive(s.scheme().plotter())
                && (plot(s.scheme()) || c.cold(s.scheme().plotter()));
    }

    private static boolean plot(Scheme s) { return s.id().startsWith("plot:"); }

    private static void strike(Circle c, Diary.Signed s, Set<String> struck, List<Happening> out) {
        Scheme x = s.scheme();
        if (s.turn() >= c.turn() || !stands(s, c)) return;
        if (plot(x) && !struck.contains(x.id())) return;
        Page g = new Page(c, Kind.STRIKE, x.id(), 110).tied(x.plotter()).of(x).cast(Role.TARGET, Ref.of(x.plotter()))
                .cast(Role.HOME, c.home());
        if (plot(x)) {
            c.w().history().stream().filter(e -> e instanceof PlotStruck k && plotId(k.plot().v()).equals(x.id()))
                    .forEach(e -> g.cites(new Fact.Told(e.id())));
        }
        switch (x.method()) {
            case BLADES -> g.say(Does.FIGHT).say(Does.FLEE);
            case POISON -> g.say(Does.CURE).say(Does.REFUSE);
            case KNIFE -> g.say(Does.FIGHT).say(Does.FLEE);
            case HAND -> g.say(Does.GUARD).say(Does.FIGHT);
        }
        out.add(g.done());
    }
}

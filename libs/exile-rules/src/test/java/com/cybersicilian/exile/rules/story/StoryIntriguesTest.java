package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.realm.RealmFixture;
import com.cybersicilian.exile.rules.realm.event.Cause;
import com.cybersicilian.exile.rules.realm.event.Head;
import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.PlotFound;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.PlotHatched;
import com.cybersicilian.exile.rules.realm.history.History;
import com.cybersicilian.exile.rules.realm.model.House;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.Ids.PlotId;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.model.Plot;
import com.cybersicilian.exile.rules.realm.model.RealmState;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * #1697: plots open Investigations. Over one history, a murder plot laid by hand is a lead for its intended victim
 * while it is afoot, and settles once it comes to light; a plot found by talk is a lead for the wronged house; a
 * plotter caught in the act needs no investigating. Every such lead builds into a questline that passes
 * {@link Checks}, with a blood ending on the plotter.
 */
class StoryIntriguesTest {
    private static final int YEARS = 120;

    private record Base(StoryWorld w, Person plotter, Person victim) {
    }

    private static Base base() {
        RealmFixture.Setup f = RealmFixture.setup(2027, 40);
        List<RealmEvent> all = new ArrayList<>();
        History.Outcome end = History.run(f.genesis(), f.world(), f.config(), YEARS, (r, x) -> all.addAll(r.events()));
        StoryWorld w = new StoryWorld(end.state(), end.world(), f.config(), all);
        List<Person> rulers = w.s.houses().stream().filter(h -> h.living() && !h.player()).map(House::id)
                .filter(h -> w.realm(h).isPresent())
                .map(w::ruler).flatMap(Optional::stream).toList();
        assertTrue(rulers.size() >= 3, "three ruling houses: a plotter's, a victim's and a witness's");
        return new Base(w, rulers.get(0), rulers.get(1));
    }

    private static Plot plot(long id, Base b) {
        int t = b.w().turn();
        return new Plot(new PlotId((int) id), Plot.Kind.MURDER, Plot.Method.POISON, Plot.Motive.GRUDGE,
                b.plotter().id(), b.plotter().house(), b.victim().house(), Optional.of(b.victim().id()),
                Optional.empty(), t - 12, t + 4, Optional.empty(), 0, 0, Cause.GENESIS);
    }

    private static PlotHatched hatched(long id, Plot p, int turn) {
        return new PlotHatched(new Head(id, turn, List.of(), LandId.NONE,
                List.of((long) p.plotter().v(), (long) p.against().v()), 0), p);
    }

    private static StoryWorld with(StoryWorld w, List<Plot> plots, List<RealmEvent> more, int nextId) {
        RealmState s = w.s;
        RealmState t = new RealmState(s.version(), s.turn(), nextId, s.holdings(), s.houses(), s.people(),
                s.lineages(), s.claims(), s.grudges(), s.wars(), s.pacts(), s.pending(), s.artifacts(), s.sites(),
                s.beasts(), plots, s.deJure());
        List<RealmEvent> history = new ArrayList<>(w.history());
        history.addAll(more);
        return new StoryWorld(t, w.w, w.c, history);
    }

    private static Optional<Lead> lead(StoryWorld w, Plot p) {
        return Hooks.find(w, Director.Config.defaults()).stream().filter(l -> l.subject().equals("plot:" + p.id().v()))
                .findFirst();
    }

    private static void playable(Lead l, StoryWorld w, Base b) {
        assertEquals(Archetype.INVESTIGATION, l.archetype());
        assertEquals(Optional.of(Ref.of(b.plotter().id())), l.role(Role.TARGET));
        Ref.PersonRef witness = (Ref.PersonRef) l.role(Role.WITNESS).orElseThrow();
        HouseId wh = w.houseOf(witness.id()).orElseThrow();
        assertTrue(!wh.equals(b.plotter().house()) && !wh.equals(b.victim().house()), "a third house knows");
        Questline q = Arcs.build(l, ArcShape.INVESTIGATION, w, Director.Config.defaults());
        assertEquals(List.of(), Checks.check(q, w), q.id());
        assertTrue(q.endings().stream().anyMatch(e -> e.verb() == Verb.SLAY
                && e.objectives().get(0).target().equals(Ref.of(b.plotter().id()))), "blood on the plotter");
        System.out.println(Outline.render(q, w));
    }

    @Test
    void aPlotAfootIsAnInvestigationUntilItComesToLight() {
        Base b = base();
        long id = b.w().s.nextId();
        Plot p = plot(id, b);
        PlotHatched h = hatched(id + 1, p, p.startTurn());
        StoryWorld afoot = with(b.w(), List.of(p), List.of(h), (int) id + 2);
        Lead l = lead(afoot, p).orElseThrow();
        assertEquals(Hook.Kind.PLOT_AFOOT, l.hook().kind());
        assertEquals(Optional.of(Ref.of(b.victim().id())), l.role(Role.PATRON), "the intended victim asks");
        playable(l, afoot, b);

        Questline q = Arcs.build(l, ArcShape.INVESTIGATION, afoot, Director.Config.defaults());
        PlotFound f = new PlotFound(new Head(id + 2, afoot.turn(), List.of(h.cause()), LandId.NONE, List.of(), 40),
                p.id(), Plot.Exposure.CONFESSION);
        StoryWorld out = with(b.w(), List.of(), List.of(h, f), (int) id + 3);
        assertEquals(Optional.of(Adapted.Closure.SETTLED), Adapt.adapt(q, out).closure(), "it came to light");
    }

    @Test
    void aPlotFoundByTalkIsAnInvestigationAndOneCaughtIsNot() {
        Base b = base();
        long id = b.w().s.nextId();
        Plot talk = plot(id, b);
        Plot caught = plot(id + 1, b);
        int t = b.w().turn();
        PlotHatched h1 = hatched(id + 2, talk, talk.startTurn());
        PlotHatched h2 = hatched(id + 3, caught, caught.startTurn());
        PlotFound f1 = new PlotFound(new Head(id + 4, t - 2, List.of(h1.cause()), LandId.NONE, List.of(), 40),
                talk.id(), Plot.Exposure.RUMOUR);
        PlotFound f2 = new PlotFound(new Head(id + 5, t - 2, List.of(h2.cause()), LandId.NONE, List.of(), 40),
                caught.id(), Plot.Exposure.CAUGHT);
        StoryWorld w = with(b.w(), List.of(), List.of(h1, h2, f1, f2), (int) id + 6);
        Lead l = lead(w, talk).orElseThrow();
        assertEquals(Hook.Kind.PLOT_FOUND, l.hook().kind());
        assertEquals(f1.id(), l.hook().event(), "the hook cites the finding");
        playable(l, w, b);
        assertEquals(Optional.empty(), lead(w, caught), "caught in the act: nothing to investigate");
    }
}

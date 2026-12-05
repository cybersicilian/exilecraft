package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.realm.calc.Dice;
import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.PlotFound;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.PlotHatched;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.PlotStruck;
import com.cybersicilian.exile.rules.realm.model.House;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.model.Plot;
import com.cybersicilian.exile.rules.story.Lead.Casting;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

import static com.cybersicilian.exile.rules.story.Hooks.ref;
import static com.cybersicilian.exile.rules.story.Hooks.seatTown;
import static com.cybersicilian.exile.rules.story.Role.*;

/**
 * Leads from plots (realms.md R1b, docs/exile-ai.md § Events, #1697), the Investigation's source. A murder plot still
 * afoot is an Investigation for its intended victim: warn them with proof, keep the proof as leverage, or cut the
 * plotter down first. A murder that struck unseen is one for the victim's house: expose the murderer, bury the proof
 * for a price, or take blood. A plot found within memory by talk, a taken letter or a confession is one too: the
 * wronged house knows, and wants proof or blood; a plotter caught in the act needs no investigating. A third house's
 * ruler, an ally of the plotter's where there is one, knows something. Plots on players' houses are the play side's
 * (#1698), never a questline.
 */
final class Intrigues {
    private static final int SALT = 9301;

    private Intrigues() {
    }

    static void find(StoryWorld w, Director.Config cfg, List<Lead> out) {
        Map<Integer, Plot> hatched = new HashMap<>();
        Map<Integer, RealmEvent> hatchedBy = new HashMap<>();
        Map<Integer, RealmEvent> struck = new HashMap<>();
        Map<Integer, PlotFound> found = new TreeMap<>();
        for (RealmEvent e : w.history()) {
            switch (e) {
                case PlotHatched h -> {
                    hatched.put(h.plot().id().v(), h.plot());
                    hatchedBy.put(h.plot().id().v(), e);
                }
                case PlotStruck s -> struck.put(s.plot().v(), e);
                case PlotFound f -> found.put(f.plot().v(), f);
                default -> { }
            }
        }
        for (Plot p : w.s.plots()) {
            boolean hit = p.struck();
            RealmEvent cause = (hit ? struck : hatchedBy).get(p.id().v());
            if (cause != null) {
                lead(w, p, hit, cause, hit ? Hook.Kind.MURDER_UNSOLVED : Hook.Kind.PLOT_AFOOT, hit ? 45 : 40, out);
            }
        }
        for (PlotFound f : found.values()) {
            Plot p = hatched.get(f.plot().v());
            if (p == null || f.how() == Plot.Exposure.CAUGHT || !w.within(f.turn(), cfg.memoryYears())) continue;
            lead(w, p, struck.containsKey(p.id().v()), f, Hook.Kind.PLOT_FOUND, 35, out);
        }
    }

    private static void lead(StoryWorld w, Plot p, boolean hit, RealmEvent cause, Hook.Kind kind, int base,
                             List<Lead> out) {
        House against = w.ix.house(p.against());
        if (p.kind() != Plot.Kind.MURDER || against == null || against.player()) return;
        Optional<Person> plotter = w.person(p.plotter()).filter(Person::alive);
        Optional<Person> patron = hit
                ? w.ruler(p.against()).filter(r -> !r.id().equals(p.plotter()))
                : p.victim().flatMap(w::person).filter(Person::alive);
        if (plotter.isEmpty() || patron.isEmpty() || patron.get().house().equals(plotter.get().house())) return;
        Optional<Person> witness = witness(w, p);
        if (witness.isEmpty()) return;
        Casting k = new Casting().put(PATRON, ref(patron.get())).put(TARGET, ref(plotter.get()))
                .put(WITNESS, ref(witness.get())).put(PLACE, w.at(p.house())).put(HOME, seatTown(w, p.against()));
        if (hit) p.victim().ifPresent(v -> k.put(FALLEN, Ref.of(v)));
        if (!k.has(PLACE)) return;
        out.add(new Lead(Hooks.hook(kind, cause.cause()), Archetype.INVESTIGATION, "plot:" + p.id().v(), k.list(),
                List.of(ArcShape.INVESTIGATION, ArcShape.BETRAYAL), base + w.recency(cause.turn())));
    }

    /** Who knows something: a ruler of a third house, an ally of the plotter's first. */
    private static Optional<Person> witness(StoryWorld w, Plot p) {
        List<Person> allies = new ArrayList<>();
        List<Person> others = new ArrayList<>();
        for (House h : w.s.houses()) {
            if (h.id().equals(p.house()) || h.id().equals(p.against()) || h.player()) continue;
            Optional<Person> r = w.ruler(h.id());
            if (r.isEmpty()) continue;
            boolean allied = w.s.pacts().stream().anyMatch(x -> x.between(h.id(), p.house()));
            (allied ? allies : others).add(r.get());
        }
        List<Person> pool = allies.isEmpty() ? others : allies;
        if (pool.isEmpty()) return Optional.empty();
        return Optional.of(pool.get(Dice.pick(w.c.seed(), 0, SALT, p.id().v(), 0, pool.size())));
    }

    /** Whether the plot a plot hook names is still a secret: afoot, or struck and never found. */
    static boolean stillSecret(Hook h, StoryWorld w) {
        Optional<Integer> id = w.event(h.event()).flatMap(e -> switch (e) {
            case PlotHatched x -> Optional.of(x.plot().id().v());
            case PlotStruck x -> Optional.of(x.plot().v());
            default -> Optional.empty();
        });
        return id.isPresent() && w.s.plots().stream().anyMatch(p -> p.id().v() == id.get());
    }
}

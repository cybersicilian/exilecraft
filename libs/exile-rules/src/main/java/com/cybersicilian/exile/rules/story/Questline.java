package com.cybersicilian.exile.rules.story;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.TreeSet;

/**
 * A questline as the director plans it (docs/exile-ai.md § What a questline is): a pure record that names only ledger
 * facts. {@code telling} is its tenor and mood (#1729). {@code wraps} is the crisis an {@link Archetype#ORDER_LINE} climbs to. {@code key} is the template text key
 * the writer replaces once it has written and checked its text (#1656); until then the templates tell it.
 */
public record Questline(String id, Archetype archetype, Optional<Archetype> wraps, ArcShape shape, Hook hook,
                        ActBand band, List<Cast> cast, List<Undertaking> undertakings, List<Ending> endings,
                        Telling telling, String key) {
    public Questline {
        cast = List.copyOf(cast);
        undertakings = List.copyOf(undertakings);
        endings = List.copyOf(endings);
    }

    /** The same questline with another cast, steps and roads. */
    public Questline with(List<Cast> newCast, List<Undertaking> steps, List<Ending> roads) {
        return new Questline(id, archetype, wraps, shape, hook, band, newCast, steps, roads, telling, key);
    }

    /** The same questline told another way. */
    public Questline told(Telling t) {
        return new Questline(id, archetype, wraps, shape, hook, band, cast, undertakings, endings, t, key);
    }

    /** A story told over several questlines' length, which moves from one mood to another: an order line or an arc. */
    public boolean storyline() {
        return archetype == Archetype.ORDER_LINE || archetype == Archetype.FIGURE_ARC;
    }

    public Optional<Ref> role(Role r) {
        return cast.stream().filter(c -> c.role() == r).map(Cast::ref).findFirst();
    }

    /** Every ledger reference the questline makes: its cast, objectives, deeds and rewards, its steps' choices too. */
    public List<Ref> refs() {
        TreeSet<Ref> all = new TreeSet<>();
        cast.forEach(c -> all.add(c.ref()));
        undertakings.forEach(u -> {
            u.stages().forEach(s -> s.objectives().forEach(o -> add(all, o)));
            u.rewards().forEach(r -> add(all, r));
            u.choice().forEach(e -> add(all, e));
        });
        endings.forEach(e -> add(all, e));
        return new ArrayList<>(all);
    }

    /** Every ending, the steps' choices first in order, then the questline's own. */
    public List<Ending> allEndings() {
        List<Ending> out = new ArrayList<>();
        undertakings.forEach(u -> out.addAll(u.choice()));
        out.addAll(endings);
        return out;
    }

    private static void add(TreeSet<Ref> all, Ending e) {
        e.objectives().forEach(o -> add(all, o));
        e.deeds().forEach(d -> {
            all.add(d.subject());
            d.object().ifPresent(all::add);
        });
        e.rewards().forEach(r -> add(all, r));
    }

    private static void add(TreeSet<Ref> all, Objective o) {
        all.add(o.target());
        o.at().ifPresent(all::add);
        o.with().ifPresent(all::add);
    }

    private static void add(TreeSet<Ref> all, Reward r) {
        all.add(switch (r) {
            case Reward.Standing s -> s.with();
            case Reward.Title t -> t.of();
            case Reward.Heirloom h -> h.artifact();
            case Reward.Coin c -> c.paidBy();
            case Reward.Place p -> p.land();
        });
    }
}

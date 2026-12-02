package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.realm.model.Site;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * What makes a questline feel like one already told (docs/quest-script.md § Variety): its kind (an order line's is the
 * crisis it climbs to), shape, tenor, mood, the verbs its roads end in, what started it, the kind of storied place it
 * goes to and the part its reversal turns on. {@link Variety} compares them and a story's memory keeps them.
 */
public record Signature(Archetype kind, ArcShape shape, Tenor tenor, Mood mood, Set<Verb> roads, Hook.Kind hook,
                        Optional<Site.Kind> place, Optional<Role> twist) {
    public Signature {
        roads = Set.copyOf(roads);
    }

    public static Signature of(Questline q, StoryWorld w) {
        Set<Verb> roads = EnumSet.noneOf(Verb.class);
        q.endings().forEach(e -> roads.add(e.verb()));
        Optional<Site.Kind> place = q.role(Role.SITE)
                .flatMap(r -> r instanceof Ref.SiteRef s ? w.site(s.id()) : Optional.empty()).map(Site::kind);
        Optional<Role> twist = q.undertakings().stream().filter(u -> u.beat() == Beat.REVERSAL).findFirst()
                .map(u -> u.stages().get(0).objectives().get(0).target())
                .flatMap(t -> q.cast().stream().filter(c -> c.ref().equals(t)).map(Cast::role).findFirst());
        return new Signature(q.wraps().orElse(q.archetype()), q.shape(), q.telling().tenor(), q.telling().mood(),
                roads, q.hook().kind(), place, twist);
    }

    /** V1: the same story, told the same way. */
    boolean sameTelling(Signature o) {
        return kind == o.kind && shape == o.shape && tenor == o.tenor && mood == o.mood;
    }

    /**
     * V2: the same kind with fewer than two of its shape, tenor, roads, place and twist changed, or with the same
     * roads and either its tenor or its mood unchanged.
     */
    boolean again(Signature o) {
        if (kind != o.kind) return false;
        boolean sameRoads = roads.equals(o.roads);
        long changed = List.of(shape != o.shape, tenor != o.tenor, !sameRoads, !place.equals(o.place),
                !twist.equals(o.twist)).stream().filter(x -> x).count();
        return changed < 2 || sameRoads && (tenor == o.tenor || mood == o.mood);
    }

    /** How alike two questlines are, 0 (nothing in common) to 1 (the same story again). */
    public double likeness(Signature o) {
        double sum = part(3, kind == o.kind) + part(2, shape == o.shape) + part(3, tenor == o.tenor)
                + part(3, mood == o.mood) + 3 * shared(roads, o.roads) + part(2, hook == o.hook)
                + part(1, place.equals(o.place)) + part(1, twist.equals(o.twist));
        return sum / 18;
    }

    private static double part(int weight, boolean same) { return same ? weight : 0; }

    private static double shared(Set<Verb> a, Set<Verb> b) {
        Set<Verb> both = new HashSet<>(a);
        both.retainAll(b);
        Set<Verb> any = new HashSet<>(a);
        any.addAll(b);
        return any.isEmpty() ? 1 : (double) both.size() / any.size();
    }
}

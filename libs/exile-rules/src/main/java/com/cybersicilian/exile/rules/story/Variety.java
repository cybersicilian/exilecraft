package com.cybersicilian.exile.rules.story;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Keeps questlines from telling the same story again (docs/quest-script.md § Variety, #1729). As a plan grows it picks,
 * for each lead, the telling least like what the plan and the memory already hold. A telling that repeats one is only
 * taken when nothing else is left, so a world never goes without: the picker always answers with one of the options.
 */
public final class Variety {
    /** A questline told: to a character, or in the world. */
    public record Told(String questline, Signature signature, int turn) {
    }

    /** What has been told, oldest first: the character's last {@link #CHARACTER}, the world's last {@link #WORLD}. */
    public record Memory(List<Told> character, List<Told> world) {
        public static final int CHARACTER = 12;
        public static final int WORLD = 48;

        public Memory {
            character = last(character, CHARACTER);
            world = last(world, WORLD);
        }

        public static Memory none() {
            return new Memory(List.of(), List.of());
        }

        /** The memory once a questline has been told to the character. A party's members each take it. */
        public Memory told(Questline q, StoryWorld w) {
            Told t = new Told(q.id(), Signature.of(q, w), w.turn());
            List<Told> mine = new ArrayList<>(character);
            mine.add(t);
            List<Told> all = new ArrayList<>(world);
            all.add(t);
            return new Memory(mine, all);
        }

        private static List<Told> last(List<Told> l, int n) {
            return List.copyOf(l.subList(Math.max(0, l.size() - n), l.size()));
        }
    }

    /** The telling chosen, and whether it tells something again because nothing else was left. */
    record Pick(Questline questline, boolean repeat) {
    }

    private record Scored(Questline q, boolean repeat, int crowded, double cost) {
    }

    /** Seasons after which a memory weighs half. */
    private static final double FADE = 8;
    /** No mood or tenor takes more than one in this many of a plan. */
    private static final int SHARE = 4;

    private final Memory memory;
    private final StoryWorld w;
    private final List<Signature> plan = new ArrayList<>();
    private final Map<Mood, Integer> moods = new EnumMap<>(Mood.class);
    private final Map<Tenor, Integer> tenors = new EnumMap<>(Tenor.class);
    private final Set<Tenor> led = EnumSet.noneOf(Tenor.class);

    Variety(Memory memory, StoryWorld w) {
        this.memory = memory;
        this.w = w;
    }

    /** The option least like what has been told; a repeat only if every option is one. */
    Pick pick(Lead l, List<Questline> options, Choices choices) {
        ArcShape best = choices.shape(l);
        Scored s = options.stream().map(q -> score(l, q, best, choices))
                .min(Comparator.comparing(Scored::repeat).thenComparingInt(Scored::crowded)
                        .thenComparingDouble(Scored::cost))
                .orElseThrow(() -> new IllegalArgumentException("no telling of " + l.subject()));
        return new Pick(s.q(), s.repeat());
    }

    private Scored score(Lead l, Questline q, ArcShape best, Choices choices) {
        Signature s = Signature.of(q, w);
        double cost = alike(s) - 0.15 * Tellings.fit(l, s.tenor(), w) + (s.shape() == best ? 0 : 0.05)
                - 0.1 * choices.suits(l, s.shape(), q.telling());
        return new Scored(q, repeats(s), crowded(s, q.storyline()), cost);
    }

    /** V1 and V2 in this plan and the character's memory; the very same signature anywhere in the world's. */
    private boolean repeats(Signature s) {
        return plan.stream().anyMatch(p -> s.sameTelling(p) || s.again(p))
                || memory.character().stream().map(Told::signature).anyMatch(p -> s.sameTelling(p) || s.again(p))
                || memory.world().stream().anyMatch(t -> t.signature().equals(s));
    }

    /** V4 and V5: a mood or tenor past its share of the plan so far, or a storyline's tenor another already leads. */
    private int crowded(Signature s, boolean storyline) {
        int cap = plan.size() / SHARE + 1;
        return (moods.getOrDefault(s.mood(), 0) >= cap ? 1 : 0) + (tenors.getOrDefault(s.tenor(), 0) >= cap ? 1 : 0)
                + (storyline && led.contains(s.tenor()) ? 1 : 0);
    }

    /** The closest match told before, the older ones weighing less. */
    private double alike(Signature s) {
        double most = plan.stream().mapToDouble(s::likeness).max().orElse(0);
        for (List<Told> l : List.of(memory.character(), memory.world())) {
            for (Told t : l) {
                double age = Math.max(0, w.turn() - t.turn());
                most = Math.max(most, s.likeness(t.signature()) * FADE / (FADE + age));
            }
        }
        return most;
    }

    void take(Questline q) {
        Signature s = Signature.of(q, w);
        plan.add(s);
        moods.merge(s.mood(), 1, Integer::sum);
        tenors.merge(s.tenor(), 1, Integer::sum);
        if (q.storyline()) led.add(s.tenor());
    }

    /** V5: a storyline told outside the plan (the saga, #1664) leads with this tenor, so no order line may. */
    void leads(Tenor t) {
        led.add(t);
    }

    /**
     * V5: the telling a crisis can become an order line in: its own when no other storyline leads with its tenor, else
     * the least familiar of those in a tenor no storyline leads with. Empty when there is none.
     */
    Optional<Questline> leading(Questline crisis, List<Questline> options) {
        if (crisis.storyline() || !led.contains(crisis.telling().tenor())) return Optional.of(crisis);
        drop(crisis);
        Optional<Questline> best = options.stream().filter(q -> !led.contains(q.telling().tenor()))
                .filter(q -> !repeats(Signature.of(q, w)))
                .min(Comparator.comparingInt((Questline q) -> crowded(Signature.of(q, w), true))
                        .thenComparingDouble(q -> alike(Signature.of(q, w))));
        take(crisis);
        return best;
    }

    /** The plan without a questline it took, so it can be told another way. */
    void drop(Questline q) {
        Signature s = Signature.of(q, w);
        plan.remove(s);
        moods.merge(s.mood(), -1, Integer::sum);
        tenors.merge(s.tenor(), -1, Integer::sum);
    }

    /** A storyline's closing mood: the first its shape allows that is not the one it opens in (V5). */
    static Questline moved(Questline q) {
        Mood end = Tellings.closes(q.shape()).stream().filter(m -> m != q.telling().mood()).findFirst().orElseThrow();
        return q.told(q.telling().closing(end));
    }

    /**
     * V3: which of a plan's questlines to offer a character next, in the plan's order: the first that differs from
     * their last in mood and in tenor, from each of their last three in one of them, and tells nothing they remember
     * again. When none does, the one least like all they remember. Never one they have been told.
     */
    public static Optional<Questline> offer(List<Questline> open, Memory m, StoryWorld w) {
        Set<String> heard = new HashSet<>();
        m.character().forEach(t -> heard.add(t.questline()));
        List<Questline> fresh = open.stream().filter(q -> !heard.contains(q.id())).toList();
        List<Signature> past = m.character().stream().map(Told::signature).toList();
        if (past.isEmpty()) return fresh.stream().findFirst();
        Signature last = past.get(past.size() - 1);
        List<Signature> three = past.subList(Math.max(0, past.size() - 3), past.size());
        return fresh.stream().filter(q -> {
            Signature s = Signature.of(q, w);
            return s.mood() != last.mood() && s.tenor() != last.tenor()
                    && three.stream().allMatch(p -> s.mood() != p.mood() || s.tenor() != p.tenor())
                    && past.stream().noneMatch(p -> s.sameTelling(p) || s.again(p));
        }).findFirst().or(() -> fresh.stream()
                .min(Comparator.comparingDouble(q -> {
                    Signature s = Signature.of(q, w);
                    return past.stream().mapToDouble(s::likeness).max().orElse(0);
                })));
    }
}

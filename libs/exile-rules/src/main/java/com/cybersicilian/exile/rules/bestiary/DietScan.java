package com.cybersicilian.exile.rules.bestiary;

import java.util.ArrayList;
import java.util.List;
import java.util.function.LongSupplier;
import java.util.function.Predicate;

/**
 * One creature's reading of what it likes out of a long list of things, in pieces: {@link #run} works until a clock
 * passes a time and is called again later, so a list of every item in the game never holds one server tick (#3489).
 * A thing is liked when the creature {@code eats} it or comes to it ({@code comesTo}). {@code eats} may belong to
 * another mod and cost a great deal each time it is asked, so {@code mayEat}, when given, says which things are worth
 * asking it about; the rest are taken as not eaten. The liked things come out in the list's order.
 */
public final class DietScan<T> {
    /** Things tested between looks at the clock; a run always tests this many, so it always gets somewhere. */
    public static final int BATCH = 32;

    private final List<T> things;
    private final Predicate<T> eats, mayEat;
    private final List<Predicate<T>> comesTo;
    private final List<T> liked = new ArrayList<>();
    private int next;
    private long asked;

    /** {@code eats} is null for a creature that only comes to things; {@code mayEat} is null to ask about them all. */
    public DietScan(List<T> things, Predicate<T> eats, Predicate<T> mayEat, List<Predicate<T>> comesTo) {
        this.things = things;
        this.eats = eats;
        this.mayEat = mayEat;
        this.comesTo = List.copyOf(comesTo);
    }

    /** Whether there is anything to ask: a creature that neither eats nor comes to anything needs no scan. */
    public boolean idle() { return eats == null && comesTo.isEmpty(); }

    /** Tests things until all are tested or {@code clock} reaches {@code until}; true once all are tested. */
    public boolean run(LongSupplier clock, long until) {
        if (idle()) next = things.size();
        while (next < things.size()) {
            int stop = Math.min(things.size(), next + BATCH);
            // The place is kept before each test, so a test that throws is not asked again by a later run.
            while (next < stop) {
                T thing = things.get(next++);
                if (likes(thing)) liked.add(thing);
            }
            if (next < things.size() && clock.getAsLong() >= until) return false;
        }
        return true;
    }

    /** Tests everything that is left, however long it takes. */
    public List<T> finish() {
        run(() -> 0L, Long.MAX_VALUE);
        return liked();
    }

    private boolean likes(T thing) {
        if (eats != null && (mayEat == null || mayEat.test(thing))) {
            asked++;
            if (eats.test(thing)) return true;
        }
        // The immutable list is indexed. Avoid an iterator for each rejected stack.
        for (int i = 0; i < comesTo.size(); i++) if (comesTo.get(i).test(thing)) return true;
        return false;
    }

    public boolean done() { return next >= things.size(); }

    /** The liked things found so far; all of them once {@link #done}. */
    public List<T> liked() { return List.copyOf(liked); }

    /** How many times {@code eats} was asked. */
    public long asked() { return asked; }
}

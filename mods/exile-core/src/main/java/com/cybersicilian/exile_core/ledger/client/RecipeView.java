package com.cybersicilian.exile_core.ledger.client;

import com.cybersicilian.exile_core.recipes.Leaf;
import com.cybersicilian.exile_core.recipes.PageKind;
import com.cybersicilian.exile_core.recipes.RecipeBook;
import com.cybersicilian.exile_core.recipes.RecipeBook.Look;
import com.cybersicilian.exile_core.recipes.Thing;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.Util;

/**
 * What a recipe spread is open on: a thing looked up one way or the other, some kinds, or some recipes of a kind. Finding
 * which recipes can be shown means reading each, so they are read a little each frame: the open kind's first, then one of
 * every other kind, to know that it has any.
 */
final class RecipeView {
    private static final long SLICE_NS = 6_000_000;

    @Nullable
    final Thing thing;
    @Nullable
    final Look look;
    private final Map<PageKind, Supplier<List<Leaf>>> kinds = new LinkedHashMap<>();
    private Map<PageKind, Reading> readings = new LinkedHashMap<>();
    private int edition = -1, told;
    PageKind open;
    int page;

    private final class Reading {
        private final PageKind kind;
        private List<Leaf> all;
        private final List<Leaf> found = new ArrayList<>();
        private int read;

        Reading(PageKind kind) { this.kind = kind; }

        boolean done() { return all != null && read >= all.size(); }

        /** Reads on until enough have been found or the time is up. */
        void read(int enough, long until) {
            if (all == null) all = kinds.get(kind).get();
            while (read < all.size() && found.size() < enough && Util.getNanos() < until) {
                Leaf leaf = all.get(read++);
                if (RecipeBook.shows(leaf)) found.add(leaf);
            }
        }
    }

    private RecipeView(@Nullable Thing thing, @Nullable Look look) {
        this.thing = thing;
        this.look = look;
    }

    static RecipeView of(Thing t, Look look) {
        RecipeView v = new RecipeView(t.times(1), look);
        RecipeBook.kinds(t, look).forEach(k -> v.kinds.put(k, () -> RecipeBook.leaves(k, t, look)));
        return v;
    }

    static RecipeView of(List<PageKind> kinds) {
        RecipeView v = new RecipeView(null, null);
        kinds.forEach(k -> v.kinds.put(k, () -> RecipeBook.leaves(k, null, Look.MAKING)));
        return v;
    }

    static RecipeView of(PageKind kind, List<Leaf> leaves) {
        RecipeView v = new RecipeView(null, null);
        v.kinds.put(kind, () -> leaves);
        return v;
    }

    /** Reads on for this frame. */
    void read() {
        if (edition != RecipeBook.edition() || told != RecipeBook.told()) {
            edition = RecipeBook.edition();
            told = RecipeBook.told();
            readings = new LinkedHashMap<>();
            kinds.keySet().forEach(k -> readings.put(k, new Reading(k)));
        }
        long until = Util.getNanos() + SLICE_NS;
        if (open != null && readings.containsKey(open)) readings.get(open).read(Integer.MAX_VALUE, until);
        for (Reading r : readings.values()) {
            if (Util.getNanos() >= until) return;
            r.read(1, until);
            if (open == null && !r.found.isEmpty()) open = r.kind;
        }
    }

    /** The kinds with a recipe to show, as far as they have been read. */
    List<PageKind> shown() { return readings.values().stream().filter(r -> !r.found.isEmpty()).map(r -> r.kind).toList(); }

    /** The open kind's recipes, as far as they have been read. */
    List<Leaf> leaves() { return open == null || !readings.containsKey(open) ? List.of() : readings.get(open).found; }

    /** Nothing more to read, and nothing found. */
    boolean empty() { return readings.values().stream().allMatch(r -> r.done() && r.found.isEmpty()); }

    void open(PageKind kind) {
        if (!kind.equals(open)) page = 0;
        open = kind;
    }
}

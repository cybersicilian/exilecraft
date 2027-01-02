package com.cybersicilian.exile_core.ledger.client;

import com.cybersicilian.exile_core.recipes.Known;
import com.cybersicilian.exile_core.recipes.Leaf;
import com.cybersicilian.exile_core.recipes.PageKind;
import com.cybersicilian.exile_core.recipes.RecipeBook;
import com.cybersicilian.exile_core.recipes.RecipeBook.Look;
import com.cybersicilian.exile_core.recipes.Thing;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Stream;
import javax.annotation.Nullable;
import net.minecraft.Util;

/**
 * What a recipe spread is open on: a thing looked up one way or the other, some kinds, or some recipes of a kind. Finding
 * which recipes can be shown means reading each, so they are read a little each frame: pack writers warm first, then
 * categories are enumerated one source at a time, then one visible leaf per kind before filling the selected kind, all
 * inside the frame slice (#3074).
 */
final class RecipeView {
    private static final long SLICE_NS = 6_000_000;

    @Nullable
    final Thing thing;
    @Nullable
    final Look look;
    private final boolean lazyKinds;
    private boolean guide, localOnly;
    private final Map<PageKind, Supplier<Stream<Leaf>>> kinds = new LinkedHashMap<>();
    private Map<PageKind, Reading> readings = new LinkedHashMap<>();
    private List<RecipeBook.Source> pendingSources;
    private final ArrayDeque<Reading> seeking = new ArrayDeque<>();
    private int previewEdition = -1;
    private int sourceCursor;
    private boolean kindsReady;
    private int edition = -1, told, snapshot = Known.snapshot();
    PageKind open;
    int page;

    private final class Reading {
        private final PageKind kind;
        private Iterator<Leaf> all;
        private boolean finished;
        private final List<Leaf> found = new ArrayList<>();

        Reading(PageKind kind) { this.kind = kind; }

        boolean done() { return finished; }

        /** Reads on until enough have been found or the time is up; checks deadline before materializing leaves (#3074). */
        void read(int enough, long until, int batch) {
            if (done() || found.size() >= enough) return;
            if (all == null) {
                if (Util.getNanos() >= until) return;
                all = kinds.get(kind).get().iterator();
            }
            while (batch-- > 0 && found.size() < enough && Util.getNanos() < until) {
                if (!all.hasNext()) { finished = true; break; }
                Leaf leaf = all.next();
                if (leaf == null) continue;
                boolean include = guide ? RecipeBook.illustrates(leaf, thing)
                        : localOnly ? RecipeBook.shows(leaf) : RecipeBook.available(leaf);
                if (include) found.add(leaf);
            }
        }
    }

    private RecipeView(@Nullable Thing thing, @Nullable Look look, boolean lazyKinds) {
        this.thing = thing;
        this.look = look;
        this.lazyKinds = lazyKinds;
        this.kindsReady = !lazyKinds;
    }

    /** Opens a thing lookup lazily: category enumeration runs inside {@link #read()} under the frame budget (#3074). */
    static RecipeView of(Thing t, Look look) {
        return new RecipeView(t.times(1), look, true);
    }

    /** A read-only example beside a visible advancement. Never passed to RecipesPage or the Plan. */
    static RecipeView guide(Thing item) {
        RecipeView v = of(item, Look.MAKING);
        v.guide = true;
        return v;
    }

    static RecipeView of(List<PageKind> kinds) {
        RecipeView v = new RecipeView(null, null, false);
        kinds.forEach(k -> v.kinds.put(k, () -> RecipeBook.browse(k, null, Look.MAKING)));
        return v;
    }

    static RecipeView of(PageKind kind, List<Leaf> leaves) {
        RecipeView v = new RecipeView(null, null, false);
        v.kinds.put(kind, () -> leaves.stream());
        return v;
    }

    /** Reads on for this frame within {@value #SLICE_NS} ns. */
    void read() {
        read(Util.getNanos() + SLICE_NS, Integer.MAX_VALUE);
    }

    /** One item card needs just a few examples per kind, under a shorter shared deadline. */
    List<Leaf> examples(long until, int count) {
        localOnly = true;
        read(until, count);
        return readings.values().stream().flatMap(r -> r.found.stream()).toList();
    }

    private void read(long until, int count) {
        if (snapshot != Known.snapshot()) {
            snapshot = Known.snapshot();
            open = null;
            page = 0;
        }
        if (!RecipeBook.isWarmed() && !RecipeBook.warmStep(until)) {
            if (previewEdition != RecipeBook.edition()) {
                readings.clear();
                open = null;
                previewEdition = RecipeBook.edition();
            }
            if (lazyKinds && !guide && !localOnly && look == Look.MAKING && readings.isEmpty()) {
                for (Leaf leaf : RecipeBook.pendingMethods(thing)) {
                    Reading preview = new Reading(leaf.kind());
                    preview.found.add(leaf);
                    readings.put(leaf.kind(), preview);
                    if (open == null) open(leaf.kind());
                }
            }
            return;
        }
        if (edition != RecipeBook.edition() || told != RecipeBook.told()) {
            edition = RecipeBook.edition();
            told = RecipeBook.told();
            readings = new LinkedHashMap<>();
            seeking.clear();
            if (lazyKinds) {
                kinds.clear();
                pendingSources = guide || localOnly ? RecipeBook.guideSources() : RecipeBook.sourceList();
                if (guide) open = null;
                sourceCursor = 0;
                kindsReady = false;
            } else {
                kinds.keySet().forEach(this::queue);
            }
        }
        if (lazyKinds && !kindsReady) {
            while (pendingSources != null && sourceCursor < pendingSources.size()) {
                if (Util.getNanos() >= until) return;
                RecipeBook.Source src = pendingSources.get(sourceCursor++);
                for (PageKind k : src.kinds(thing, look)) {
                    consider(k);
                    if (!guide && !localOnly) RecipeBook.alternatives(k).forEach(this::consider);
                }
            }
            kindsReady = true;
            pendingSources = null;
        }
        if (guide && open != null) return;
        // Rotate even if materializing one provider exhausted this frame. A large or
        // mostly undiscovered first kind must not hide the rest of the methods.
        if (open != null && !readings.containsKey(open)) {
            open = null;
            page = 0;
        }
        while (!seeking.isEmpty() && Util.getNanos() < until) {
            Reading r = seeking.removeFirst();
            int target = localOnly ? count : 1;
            r.read(target, until, 32);
            if (!r.done() && r.found.size() < target) seeking.addLast(r);
            if (open == null && !r.found.isEmpty()) open(r.kind);
            if (guide && open != null) return;
        }
        if (open != null && readings.get(open).done() && leaves().isEmpty()) {
            open = null;
            page = 0;
            open = readings.values().stream().filter(r -> !r.found.isEmpty()).map(r -> r.kind).findFirst().orElse(null);
        }
        if (open != null && !guide && !localOnly) readings.get(open).read(count, until, Integer.MAX_VALUE);
    }

    private void consider(PageKind k) {
        if (kinds.containsKey(k)) return;
        kinds.put(k, () -> guide || localOnly ? RecipeBook.guideSources().stream()
                .flatMap(s -> s.leaves(k, thing, look).stream()) : RecipeBook.browse(k, thing, look));
        queue(k);
    }

    private void queue(PageKind k) {
        Reading reading = new Reading(k);
        readings.put(k, reading);
        seeking.addLast(reading);
    }

    boolean searching() { return !RecipeBook.isWarmed() || !kindsReady || !seeking.isEmpty(); }

    /** The kinds with a recipe to show, as far as they have been read. */
    List<PageKind> shown() { return readings.values().stream().filter(r -> !r.found.isEmpty()).map(r -> r.kind).toList(); }

    /** The open kind's recipes, as far as they have been read. */
    List<Leaf> leaves() { return open == null || !readings.containsKey(open) ? List.of() : readings.get(open).found; }

    /** Nothing more to read, and nothing found. False while writers or categories are still loading (#3074). */
    boolean empty() {
        return RecipeBook.isWarmed() && kindsReady && readings.values().stream().allMatch(r -> r.done() && r.found.isEmpty());
    }

    void open(PageKind kind) {
        if (!kind.equals(open)) page = 0;
        open = kind;
    }
}

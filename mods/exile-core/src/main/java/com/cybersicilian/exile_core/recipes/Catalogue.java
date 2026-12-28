package com.cybersicilian.exile_core.recipes;

import com.cybersicilian.exile.rules.recipes.Query;
import com.cybersicilian.exile.rules.text.Search;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import net.minecraft.Util;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;

/** Every thing the character has met, in the order of the creative tabs, and the search over them. */
public final class Catalogue {
    /** How long one frame may spend reading words for a search, or building the cold catalogue (#3074). */
    private static final long SLICE_NS = 4_000_000, BUILD_SLICE_NS = 3_000_000;
    private static final int CHECK_STEP = 64;

    /** A thing and the words it is found by, each read once, when a search first needs them. */
    public static final class Entry implements Query.Words {
        public final Thing thing;
        private String name, mod, tags, tooltip;

        private Entry(Thing thing) { this.thing = thing; }

        @Override
        public String name() { return name != null ? name : (name = Search.plain(thing.name().getString())); }

        @Override
        public String mod() {
            if (mod == null) {
                String ns = thing.id().getNamespace();
                mod = MOD_WORDS.get(ns);
                if (mod == null) {
                    mod = Search.plain(ns + " " + modName(ns));
                    MOD_WORDS.putIfAbsent(ns, mod);
                }
            }
            return mod;
        }

        @Override
        public String tags() { return tags != null ? tags : (tags = Search.plain(thing.tags().map(Object::toString).collect(Collectors.joining(" ")))); }

        @Override
        public String tooltip() {
            if (tooltip == null) {
                try {
                    tooltip = Search.plain(thing.tooltip().stream().map(Component::getString).collect(Collectors.joining("\n")));
                } catch (RuntimeException e) {   // another mod's tooltip failed: found by its name
                    tooltip = name();
                }
            }
            return tooltip;
        }
    }

    /** The words any thing is found by, met or not: a stack in an open container ({@code ledger/client/SlotDimmer}). */
    public static Entry words(Thing thing) { return new Entry(thing); }

    private static RecipeBook.Library from;
    private static java.util.Iterator<Thing> rawItems, rawEffects;
    private static int knownCursor, generation;
    private static List<Entry> everything, all = new ArrayList<>(), allView = Collections.unmodifiableList(all);
    private static boolean everythingReady, allReady;

    private Catalogue() {}

    private static final java.util.concurrent.ConcurrentMap<String, String> MOD_WORDS =
            new java.util.concurrent.ConcurrentHashMap<>();

    /** A disconnect invalidates the source even when the next server reuses the same library (or none). */
    static void releaseSources() {
        MOD_WORDS.clear();
        from = null;
        everything = null;
        rawItems = rawEffects = null;
        everythingReady = false;
    }

    /** Discovery alone can reuse the expensive source scan within a connection. */
    static void reload() {
        if (RecipeBook.library() != from) releaseSources();
        all = new ArrayList<>();
        allView = Collections.unmodifiableList(all);
        knownCursor = 0;
        allReady = false;
        generation++;
    }

    public static String modName(String ns) {
        return ModList.get().getModContainerById(ns).map(c -> c.getModInfo().getDisplayName()).orElse(ns);
    }

    /** Increments whenever the catalogue resets on reload or newly discovered items (#3074). */
    public static int generation() { return generation; }

    /** True once every visible and discovered entry has been materialized for the current generation. */
    public static boolean ready() { return allReady; }

    /**
     * The known catalogue entries, materialized incrementally within {@value #BUILD_SLICE_NS} ns per frame on cold
     * opens or reloads (#3074). Returns the same growing unmodifiable view until {@link #reload()} runs.
     */
    public static List<Entry> all() {
        if (!allReady) step(Util.getNanos() + BUILD_SLICE_NS);
        return allView;
    }

    /** Advances cold catalogue materialization up to {@code until} nanoseconds. */
    private static void step(long until) {
        if (everything == null) {
            from = RecipeBook.library();
            rawItems = from != null ? from.everythingIterator() : items();
            rawEffects = EffectThing.all().iterator();
            everything = new ArrayList<>();
            everythingReady = false;
            knownCursor = 0;
            all.clear();
            allReady = false;
        }
        if (!everythingReady) {
            int checked = 0;
            while (rawItems.hasNext()) {
                Thing t = rawItems.next();
                if (!RecipeBook.hidden(t)) everything.add(new Entry(t));
                if ((++checked & (CHECK_STEP - 1)) == 0 && Util.getNanos() >= until) {
                    advanceKnown(until);
                    return;
                }
            }
            while (rawEffects.hasNext()) {
                Thing t = rawEffects.next();
                if (!RecipeBook.hidden(t)) everything.add(new Entry(t));
                if ((++checked & (CHECK_STEP - 1)) == 0 && Util.getNanos() >= until) {
                    advanceKnown(until);
                    return;
                }
            }
            everythingReady = true;
            // Release raw staging lists so retained heap only holds the final Entry list.
            rawItems = null;
            rawEffects = null;
        }
        advanceKnown(until);
        if (everythingReady && knownCursor >= everything.size()) allReady = true;
    }

    private static void advanceKnown(long until) {
        int checked = 0;
        while (knownCursor < everything.size()) {
            Entry e = everything.get(knownCursor++);
            if (Known.knows(e.thing)) all.add(e);
            if ((++checked & (CHECK_STEP - 1)) == 0 && Util.getNanos() >= until) return;
        }
    }

    /** With no library to say: each item as it is made. */
    private static java.util.Iterator<Thing> items() {
        return BuiltInRegistries.ITEM.stream().map(ItemStack::new).filter(s -> !s.isEmpty()).map(s -> (Thing) ItemThing.of(s)).iterator();
    }

    /**
     * A search under way: finds more each time it is asked, until it has read every entry. One cursor reads each entry
     * once, through the filters first (cheap, and they spare reading the words of an entry they drop) and then the
     * words, all inside the frame's slice (#3083, #3074). Handles {@code in} growing across frames without restarting.
     */
    public static final class Sift {
        private final List<Entry> in, found = new ArrayList<>();
        private final Query query;
        private final Predicate<? super Entry> keep;
        private final int gen;
        private int read;

        public Sift(List<Entry> in, Query query) { this(in, query, null); }

        /** {@code keep}: the filters on, or null for none. */
        public Sift(List<Entry> in, Query query, Predicate<? super Entry> keep) {
            this.in = in;
            this.query = query;
            this.keep = keep;
            this.gen = generation;
        }

        public boolean over(List<Entry> list) { return in == list && gen == generation; }

        /** What has been found so far; the same list, growing as {@code in} and the scan advance. */
        public List<Entry> found() {
            if (query.empty() && keep == null) return in;
            for (long until = Util.getNanos() + SLICE_NS; read < in.size() && Util.getNanos() < until; read++) {
                Entry e = in.get(read);
                if ((keep == null || keep.test(e)) && query.finds(e)) found.add(e);
            }
            return found;
        }

        public boolean done() { return read >= in.size() && (in != allView || allReady); }
    }
}

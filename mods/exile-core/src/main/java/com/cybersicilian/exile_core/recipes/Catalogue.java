package com.cybersicilian.exile_core.recipes;

import com.cybersicilian.exile.rules.recipes.Query;
import com.cybersicilian.exile.rules.text.Search;
import com.cybersicilian.exile_core.client.perf.PerfProfiles;
import com.google.common.collect.Iterators;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import javax.annotation.Nullable;
import net.minecraft.Util;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;

/** Every thing the character has met, in the order of the creative tabs, and the search over them. */
public final class Catalogue {
    /** How long one frame may spend reading words for a search, or building the cold catalogue (#3074). */
    private static final long SLICE_NS = 4_000_000, BUILD_SLICE_NS = 3_000_000;
    private static final int CHECK_STEP = 64;

    static final boolean DEFER = PerfProfiles.launchOption("ledgerItems", true);

    /** One candidate per source ingredient, including hidden ones, so filtering cannot bypass the time check. */
    public interface Provider {
        Iterator<? extends Candidate> candidates();
    }

    /** Snapshot references one group at a time. Never hold a live mod collection iterator across frames.
     * Stream.flatMap(...).iterator() would convert the entire first group on the first hasNext. */
    public static <G, V> Iterator<Candidate> grouped(Collection<G> groups,
            Function<G, ? extends Collection<? extends V>> members, Function<V, Candidate> candidate) {
        return Iterators.concat(Iterators.transform(List.copyOf(groups).iterator(), group ->
                Iterators.transform(List.copyOf(members.apply(group)).iterator(), candidate::apply)));
    }

    private interface Slot {}

    public interface Candidate extends Slot {
        default boolean discovered() { return true; }
        /** Absent keys on deferred providers require a conservative replay. */
        @Nullable default ResourceLocation discoveryItem() { return null; }
        /** Resolve on the client thread. Null means the source hides this candidate. */
        @Nullable Thing visible();
    }

    /** A thing and the words it is found by, each read once, when a search first needs them. */
    public static final class Entry implements Query.Words, Slot {
        public final Thing thing;
        private String name, mod, tags, tooltip;

        private final int index;
        private Entry(Thing thing, int index) { this.thing = thing; this.index = index; }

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
    public static Entry words(Thing thing) { return new Entry(thing, -1); }

    private static RecipeBook.Library from;
    private static Iterator<? extends Candidate> raw;
    private static int knownCursor, generation;
    private static DiscoveryIndex waiting = new DiscoveryIndex();
    private static boolean unindexed;
    private static List<Slot> everything;
    private static List<Entry> all = new ArrayList<>(), allView = Collections.unmodifiableList(all);
    private static boolean allReady;

    private Catalogue() {}

    private static final java.util.concurrent.ConcurrentMap<String, String> MOD_WORDS =
            new java.util.concurrent.ConcurrentHashMap<>();

    /** A disconnect invalidates the source even when the next server reuses the same library (or none). */
    static void releaseSources() {
        MOD_WORDS.clear();
        from = null;
        everything = null;
        raw = null;
    }

    /** Discovery alone can reuse the expensive source scan within a connection. */
    static void reload() {
        if (RecipeBook.library() != from) releaseSources();
        waiting = new DiscoveryIndex();
        unindexed = false;
        all = new ArrayList<>();
        allView = Collections.unmodifiableList(all);
        knownCursor = 0;
        allReady = false;
        generation++;
    }

    static void discovered(List<String> ids) {
        if (unindexed || RecipeBook.library() != from) { reload(); return; }
        waiting.release(ids);
        if (waiting.pending()) allReady = false;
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
        return all(Util.getNanos() + BUILD_SLICE_NS);
    }

    public static List<Entry> all(long until) {
        if (!allReady && Util.getNanos() < until) step(until);
        return allView;
    }

    /** Advances cold catalogue materialization up to {@code until} nanoseconds. */
    private static void step(long until) {
        if (everything == null) {
            from = RecipeBook.library();
            Iterator<? extends Candidate> source = from == null ? items()
                    : DEFER && from instanceof Provider provider ? provider.candidates() : direct(from.everythingIterator());
            raw = Iterators.concat(source, direct(EffectThing.all().iterator()));
            everything = new ArrayList<>();
            knownCursor = 0;
            all.clear();
        }
        int checked = 0;
        boolean inserted = false;
        while (true) {
            int retry = waiting.poll();
            if (retry < 0 && knownCursor == everything.size()) {
                if (raw == null || !raw.hasNext()) {
                    raw = null;
                    allReady = true;
                    return;
                }
                everything.add(raw.next());
            }
            int index = retry >= 0 ? retry : knownCursor++;
            Slot slot = everything.get(index);
            if (slot instanceof Candidate candidate && candidate.discovered()) {
                Thing thing = candidate.visible();
                // A null slot remembers an exclusion. Pending candidates survive discovery changes.
                slot = thing == null || RecipeBook.hidden(thing) ? null : new Entry(thing, index);
                everything.set(index, slot);
            }
            if (slot instanceof Candidate missing) {
                ResourceLocation key = missing.discoveryItem();
                if (key == null) unindexed = true;
                else waiting.deferItem(key, index);
            } else if (slot instanceof Entry entry) {
                if (!Known.knows(entry.thing)) waiting.defer(entry.thing.family(), index);
                else if (retry < 0) all.add(entry);
                else {
                    int at = Collections.binarySearch(all, entry, java.util.Comparator.comparingInt(e -> e.index));
                    if (at < 0) all.add(-at - 1, entry);
                    // A filter cursor may already be beyond the insertion, including on a later frame.
                    if (!inserted) { generation++; inserted = true; }
                }
            }
            if ((++checked & (CHECK_STEP - 1)) == 0 && Util.getNanos() >= until) return;
        }
    }

    private static Iterator<Candidate> direct(Iterator<? extends Thing> source) {
        return Iterators.transform(source, thing -> () -> thing);
    }

    /** The inventory can browse before JEI starts. Defer unknown stacks just like the JEI provider. */
    private static Iterator<Candidate> items() {
        return Iterators.transform(BuiltInRegistries.ITEM.iterator(), RegistryItem::new);
    }

    private record RegistryItem(Item item) implements Candidate {
        @Override public ResourceLocation discoveryItem() { return BuiltInRegistries.ITEM.getKey(item); }
        @Override public boolean discovered() { return !DEFER || !Known.on() || Known.knowsItem(discoveryItem()); }

        @Override public Thing visible() {
            ItemStack stack = new ItemStack(item);
            return stack.isEmpty() ? null : ItemThing.of(stack);
        }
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
        public List<Entry> found() { return found(Util.getNanos() + SLICE_NS); }

        public List<Entry> found(long until) {
            if (query.empty() && keep == null) return in;
            for (; read < in.size() && Util.getNanos() < until; read++) {
                Entry e = in.get(read);
                if ((keep == null || keep.test(e)) && query.finds(e)) found.add(e);
            }
            return found;
        }

        public boolean done() { return read >= in.size() && (in != allView || allReady); }
    }
}

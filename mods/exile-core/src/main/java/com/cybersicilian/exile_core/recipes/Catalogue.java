package com.cybersicilian.exile_core.recipes;

import com.cybersicilian.exile.rules.recipes.Query;
import com.cybersicilian.exile.rules.text.Search;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.minecraft.Util;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;

/** Every thing the character has met, in the order of the creative tabs, and the search over them. */
public final class Catalogue {
    /** How long one frame may spend reading words for a search: the rest is found over the next frames. */
    private static final long SLICE_NS = 4_000_000;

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
                mod = Search.plain(ns + " " + modName(ns));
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

    private static List<Entry> everything, all;

    private Catalogue() {}

    /** What is there, or what of it has been met, changed. */
    static void reload() {
        if (RecipeBook.library() != from) everything = null;
        all = null;
    }

    private static RecipeBook.Library from;

    public static String modName(String ns) {
        return ModList.get().getModContainerById(ns).map(c -> c.getModInfo().getDisplayName()).orElse(ns);
    }

    /** The same list until it changes. */
    public static List<Entry> all() {
        if (everything == null) {
            from = RecipeBook.library();
            everything = Stream.concat((from != null ? from.everything() : items()).stream(), EffectThing.all()).filter(t -> !RecipeBook.hidden(t)).map(Entry::new).toList();
            all = null;
        }
        if (all == null) all = everything.stream().filter(e -> Known.knows(e.thing)).toList();
        return all;
    }

    /** With no library to say: each item as it is made. */
    private static List<Thing> items() {
        return BuiltInRegistries.ITEM.stream().map(ItemStack::new).filter(s -> !s.isEmpty()).map(s -> (Thing) ItemThing.of(s)).toList();
    }

    /**
     * A search under way: finds more each time it is asked, until it has read every entry. One cursor reads each entry
     * once, through the filters first (cheap, and they spare reading the words of an entry they drop) and then the
     * words, all inside the frame's slice (#3083).
     */
    public static final class Sift {
        private final List<Entry> in, found = new ArrayList<>();
        private final Query query;
        private final Predicate<? super Entry> keep;
        private int read;

        public Sift(List<Entry> in, Query query) { this(in, query, null); }

        /** {@code keep}: the filters on, or null for none. */
        public Sift(List<Entry> in, Query query, Predicate<? super Entry> keep) {
            this.in = in;
            this.query = query;
            this.keep = keep;
        }

        public boolean over(List<Entry> list) { return in == list; }

        /** What has been found so far; the same list, growing. */
        public List<Entry> found() {
            if (query.empty() && keep == null) return in;
            for (long until = Util.getNanos() + SLICE_NS; read < in.size() && Util.getNanos() < until; read++) {
                Entry e = in.get(read);
                if ((keep == null || keep.test(e)) && query.finds(e)) found.add(e);
            }
            return found;
        }
    }
}

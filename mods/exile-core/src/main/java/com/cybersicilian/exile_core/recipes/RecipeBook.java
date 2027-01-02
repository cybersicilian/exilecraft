package com.cybersicilian.exile_core.recipes;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.recipes.page.Page;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Stream;
import javax.annotation.Nullable;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Every recipe the Ledger can show: the pack's own pages, which any Exile mod adds with {@link #add}, and what other mods
 * tell the recipe library ({@link #library}, set by {@code compat/jei} when JEI is here). A thing in
 * {@code #c:hidden_from_recipe_viewers} is left out, and so is a recipe that only makes such things. Whether the
 * character has met a thing is {@link Known}'s to say. Client side.
 */
public final class RecipeBook {
    public static final TagKey<Item> HIDDEN = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "hidden_from_recipe_viewers"));

    /** Which way a thing is looked up: what makes it, or what it makes. */
    public enum Look { MAKING, USING }

    /** Where recipes come from. A null thing asks for all of a kind. */
    public interface Source {
        Collection<PageKind> kinds(@Nullable Thing t, Look look);

        List<Leaf> leaves(PageKind kind, @Nullable Thing t, Look look);

        /** What the kind's recipes are made at. */
        List<Things> makers(PageKind kind);
    }

    /** What another mod's own screens show and take. */
    public interface Screens {
        /** The thing drawn under the mouse (a tank, a filter), or null. */
        @Nullable
        default Thing under(Screen screen, double mx, double my) { return null; }

        /** Where a sketch of the thing can be put down (a filter, a pattern). */
        default List<Target> targets(Screen screen, Thing t) { return List.of(); }

        /** Laying a leaf that says nothing of the screen itself out on it, or null. */
        @Nullable
        default Leaf.Fill fill(AbstractContainerScreen<?> screen, Leaf leaf) { return null; }

        /** Making a pattern of each leaf on the screen, or null when it makes none. */
        @Nullable
        default Runnable patterns(AbstractContainerScreen<?> screen, List<Leaf> leaves) { return null; }

        /** Whether any crafting recipe can be laid out on it. */
        default boolean crafts(AbstractContainerScreen<?> screen) { return false; }

        /** What it crafts from besides what is carried. */
        default List<Thing> holds(AbstractContainerScreen<?> screen) { return List.of(); }
    }

    /** The other mods' recipes, and every thing there is. */
    public interface Library extends Source, Screens {
        List<Thing> everything();

        /** Ordered client-thread enumeration; implementations may avoid materializing the whole catalogue. */
        default java.util.Iterator<Thing> everythingIterator() { return everything().iterator(); }

        /** The thing with this key, of a kind only another mod knows, or null. */
        @Nullable
        Thing byKey(String key);
    }

    /** A place on an open screen that takes a sketch of a thing, in screen pixels, and giving it. */
    public record Target(int x, int y, int w, int h, Runnable take) {
        public boolean in(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    }

    /** What a mod's pages are written with. */
    public static final class Writer {
        private final List<Alternative> alternatives = new ArrayList<>();
        private final Map<PageKind, List<Page>> pages = new LinkedHashMap<>();
        private final Map<ResourceLocation, List<Things>> makers = new LinkedHashMap<>();
        private final List<Predicate<Leaf>> drops = new ArrayList<>();
        private final Set<ResourceLocation> without = new HashSet<>();
        private final List<Supplier<Page>> later = new ArrayList<>();

        /** Another diagram for the same recipe. Only the full browser needs it, never the plan or reverse index. */
        public void alternative(PageKind from, PageKind to, Function<Leaf, Leaf> diagram) {
            alternatives.add(new Alternative(from, to, diagram));
        }

        public void page(Page p) { pages.computeIfAbsent(p.kind(), k -> new ArrayList<>()).add(p); }

        /** A page written once every mod has written its own. */
        public void later(Supplier<Page> p) { later.add(p); }

        /** Leaves out the page with this id, which another page says better. */
        public void without(ResourceLocation id) { without.add(id); }

        private int deferred;
        private PageIndex index;

        /** Resume on the client thread. Never publish a partially populated index. */
        boolean finish(java.util.function.BooleanSupplier expired) {
            while (deferred < later.size()) {
                if (expired.getAsBoolean()) return false;
                page(later.get(deferred++).get());
            }
            if (index == null) index = new PageIndex(pages, makers, without);
            return index.finish(expired);
        }

        public void maker(PageKind kind, Things at) { maker(kind.id(), at); }

        /** What another mod's kind of recipe is made at in this pack. */
        public void maker(ResourceLocation kind, Things at) {
            if (!at.isEmpty()) makers.computeIfAbsent(kind, k -> new ArrayList<>()).add(at);
        }

        /** Leaves other mods' recipes out: those a page here already shows. Test the kind first; outputs are slow to read. */
        public void drop(Predicate<Leaf> which) { drops.add(which); }
    }

    private static final List<Consumer<Writer>> WRITERS = new ArrayList<>();
    private static final List<Screens> SCREENS = new ArrayList<>();
    private static final List<Source> SOURCES = new ArrayList<>();
    private static final List<Predicate<ItemStack>> HIDE = new ArrayList<>();
    private static final List<Function<ItemStack, List<Thing>>> LISTS = new ArrayList<>();
    private static Library library;
    private static Written written;
    private static Writer pendingWriter;
    private static int writerCursor, edition, told;

    private RecipeBook() {}

    /** Adds a mod's pages; called again whenever the tables behind them change. Client setup. */
    public static void add(Consumer<Writer> pages) { WRITERS.add(pages); }

    /** Adds what a mod's screens show and take. Client setup. */
    public static void screens(Screens s) { SCREENS.add(s); }

    /** Adds recipes that are not written out beforehand. Client setup. */
    public static void source(Source s) { SOURCES.add(s); }

    /** The library other mods' recipes are read from, or null when there is none now. */
    public static void library(@Nullable Library l) {
        library = l;
        reload();
    }

    @Nullable
    public static Library library() { return library; }

    /** Revisit visible recipes and plans without rebuilding the writers or re-indexing the plugins. */
    static void discovered(List<String> ids) {
        edition++;
        Catalogue.discoveryChanged();
        MakeNow.discovered(ids);
    }

    static void discoveryChanged() {
        edition++;
        Catalogue.discoveryChanged();
        MakeNow.discoveryChanged();
    }

    /** The tables changed: the pages are written again when next looked at. */
    public static void reload() {
        written = null;
        pendingWriter = null;
        writerCursor = 0;
        edition++;
        Catalogue.reload();
        MakeNow.reload();
    }

    /** True once all pack recipe writers have run and indexed for the current edition (#3074). */
    public static boolean isWarmed() { return written != null; }

    /**
     * Runs writers, deferred pages and indexing until the client deadline in nanoseconds (#3074).
     * Returns true once {@link #written()} is ready without blocking.
     */
    public static boolean warmStep(long until) {
        if (written != null) return true;
        if (net.minecraft.Util.getNanos() >= until) return false;
        if (pendingWriter == null) {
            pendingWriter = new Writer();
            writerCursor = 0;
        }
        while (writerCursor < WRITERS.size()) {
            Consumer<Writer> add = WRITERS.get(writerCursor++);
            try {
                add.accept(pendingWriter);
            } catch (RuntimeException e) {
                ExileCore.LOGGER.error("The Ledger could not write some recipe pages", e);
            }
            if (net.minecraft.Util.getNanos() >= until) return false;
        }
        if (!pendingWriter.finish(() -> net.minecraft.Util.getNanos() >= until)) return false;
        written = new Written(pendingWriter);
        pendingWriter = null;
        writerCursor = 0;
        more();
        return true;
    }

    /** One native diagram per method for the browser while reverse lookups are still building. */
    public static List<Leaf> pendingMethods(Thing thing) {
        if (pendingWriter == null || pendingWriter.index == null) return List.of();
        return pendingWriter.index.methods(thing.key()).stream().filter(RecipeBook::available).toList();
    }

    private static Written written() {
        if (written == null) warmStep(Long.MAX_VALUE);
        return written;
    }

    /** A source has more to tell: what is open is read again. */
    public static void more() { told++; }

    /** Counts every time there was more to tell. */
    public static int told() { return told; }

    /** Passive illustrations use local pages only. No server lookups for loot or locations. */
    public static List<Source> guideSources() {
        return library == null ? List.of(written()) : List.of(written(), library);
    }

    /** The active recipe sources in canonical order (pack pages, extra sources, then external library) (#3074). */
    public static List<Source> sourceList() {
        List<Source> out = new ArrayList<>(SOURCES.size() + 2);
        out.add(written());
        out.addAll(SOURCES);
        if (library != null) out.add(library);
        return out;
    }

    private static Stream<Source> sources() {
        return Stream.concat(Stream.concat(Stream.of(written()), SOURCES.stream()), library == null ? Stream.empty() : Stream.of(library));
    }

    private static Stream<Screens> everyScreens() { return library == null ? SCREENS.stream() : Stream.concat(SCREENS.stream(), Stream.of(library)); }

    /** Counts every change to what can be shown. */
    public static int edition() { return edition; }

    /** The pack's own pages. */
    public static Collection<Page> pages() { return written().pages.values().stream().flatMap(List::stream).toList(); }

    // ---- looking things up -------------------------------------------------------------------------------------

    /** The kinds with a recipe for a thing, whether or not any can be shown. */
    public static List<PageKind> kinds(@Nullable Thing t, Look look) {
        Set<PageKind> out = new LinkedHashSet<>();
        sources().forEach(s -> out.addAll(s.kinds(t, look)));
        return List.copyOf(out);
    }

    /** A kind's recipes for a thing, whether or not they can be shown ({@link #shows}). */
    public static List<Leaf> leaves(PageKind kind, @Nullable Thing t, Look look) {
        return sources().flatMap(s -> s.leaves(kind, t, look).stream()).toList();
    }

    private record Alternative(PageKind from, PageKind to, Function<Leaf, Leaf> diagram) {}

    public static Stream<PageKind> alternatives(PageKind from) {
        return written().alternatives.stream().filter(a -> a.from.equals(from)).map(Alternative::to);
    }

    /**
     * Extra diagrams use indexed pack pages after removals. Each step yields at most one diagram
     * (null if inapplicable) so even a long run of rejected candidates respects the reader's deadline.
     */
    public static Stream<Leaf> browse(PageKind kind, @Nullable Thing t, Look look) {
        Stream<Leaf> result = leaves(kind, t, look).stream();
        for (Alternative a : written().alternatives) {
            if (!a.to.equals(kind)) continue;
            Stream<Leaf> originals = written().leaves(a.from, t, look).stream();
            // Looking up a bench as a station must never imply it is a hand ingredient.
            result = Stream.concat(result, originals.map(leaf -> look == Look.USING && t != null
                    && leaf.inputs().stream().noneMatch(slot -> slot.takes(t)) ? null : a.diagram.apply(leaf)));
        }
        return result;
    }

    /** All compatible stations for browsing, including undiscovered alternatives. */
    public static List<Things> makers(PageKind kind) {
        Set<String> seen = new LinkedHashSet<>();
        Stream<Things> options = written == null && pendingWriter != null && pendingWriter.index != null
                ? pendingWriter.makers.getOrDefault(kind.id(), List.of()).stream()
                        .filter(m -> !m.isEmpty() && m.options().stream().anyMatch(t -> !hidden(t)))
                : allMakers(kind);
        return options.flatMap(m -> m.displayed().options().stream())
                .filter(option -> seen.add(option.key())).map(Things::of).toList();
    }

    private static Stream<Things> allMakers(PageKind kind) {
        return sources().flatMap(s -> s.makers(kind).stream()).filter(m -> !m.isEmpty() && m.options().stream().anyMatch(t -> !hidden(t)));
    }

    /** A saved way is subject to the same discovery and planning checks as an automatic choice. */
    @Nullable
    public static Leaf find(Thing t, ResourceLocation kind, ResourceLocation id) {
        if (!Known.visible(t)) return null;
        return sources().flatMap(s -> s.kinds(t, Look.MAKING).stream().filter(k -> k.id().equals(kind))
                .flatMap(k -> s.leaves(k, t, Look.MAKING).stream())).filter(l -> id.equals(l.id()) && l.plans() && shows(l)).findFirst().orElse(null);
    }

    /** The recipes that make a thing and can be counted with. */
    public static List<Leaf> ways(Thing t) {
        if (!Known.visible(t)) return List.of();
        return kinds(t, Look.MAKING).stream().flatMap(k -> leaves(k, t, Look.MAKING).stream()).filter(l -> l.plans() && shows(l)).toList();
    }

    /** Reads the things still wanted off a written list another mod makes (a clipboard). Client setup. */
    public static void lists(Function<ItemStack, List<Thing>> read) { LISTS.add(read); }

    /** What a written list still wants; empty when the item is none. */
    public static List<Thing> list(ItemStack stack) { return LISTS.stream().flatMap(l -> l.apply(stack).stream()).toList(); }

    /** Leaves more things out than the tag names. Client setup. */
    public static void hide(Predicate<ItemStack> which) { HIDE.add(which); }

    public static boolean hidden(Thing t) {
        ItemStack s = t.stack();
        return s.is(HIDDEN) || !s.isEmpty() && HIDE.stream().anyMatch(h -> h.test(s));
    }

    // ---- other mods' screens ------------------------------------------------------------------------------------

    /** The thing another mod draws under the mouse on its screen, or null. */
    @Nullable
    public static Thing under(Screen screen, double mx, double my) {
        return everyScreens().map(s -> s.under(screen, mx, my)).filter(Objects::nonNull).findFirst().orElse(null);
    }

    /** Where on a screen a sketch of the thing can be put down. */
    public static List<Target> targets(Screen screen, Thing t) { return everyScreens().flatMap(s -> s.targets(screen, t).stream()).toList(); }

    /** Laying a leaf's things out on an open screen, or null when that screen does not make it. */
    @Nullable
    public static Leaf.Fill fill(AbstractContainerScreen<?> screen, Leaf leaf) {
        Leaf.Fill own = leaf.fill(screen);
        return own != null ? own : everyScreens().map(s -> s.fill(screen, leaf)).filter(Objects::nonNull).findFirst().orElse(null);
    }

    @Nullable
    public static Runnable patterns(AbstractContainerScreen<?> screen, List<Leaf> leaves) {
        return everyScreens().map(s -> s.patterns(screen, leaves)).filter(Objects::nonNull).findFirst().orElse(null);
    }

    public static boolean crafts(AbstractContainerScreen<?> screen) { return everyScreens().anyMatch(s -> s.crafts(screen)); }

    public static List<Thing> holds(AbstractContainerScreen<?> screen) { return everyScreens().flatMap(s -> s.holds(screen).stream()).toList(); }

    // ---- what shows --------------------------------------------------------------------------------------------

    /** A visible step can teach an item before the player has made it. This illustration grants no discovery. */
    public static boolean illustrates(Leaf leaf, Thing target) {
        return available(leaf) && !hidden(target) && leaf.outputs().stream().anyMatch(o -> o.takes(target))
                && !leaf.inputs().isEmpty() && leaf.inputs().stream().noneMatch(i -> i.takes(target))
                // A material tag may contain both the pack's chosen ingot and hidden duplicates.
                && Stream.of(leaf.inputs(), leaf.catalysts()).flatMap(List::stream)
                        .noneMatch(slot -> !slot.isEmpty() && slot.options().stream().allMatch(RecipeBook::hidden));
    }

    /** The recipe browser respects pack removals and hidden outputs, independently of discovery. */
    public static boolean available(Leaf leaf) {
        if (!(leaf instanceof Page) && written().drops.stream().anyMatch(d -> d.test(leaf))) return false;
        List<Things> out = leaf.outputs();
        if (!out.isEmpty() && out.stream().allMatch(o -> !o.isEmpty() && o.options().stream().allMatch(RecipeBook::hidden))) return false;
        return true;
    }

    /** Discovery still governs plan choices, autofill and passive hints. */
    public static boolean shows(Leaf leaf) {
        if (!available(leaf)) return false;
        if (!Known.on()) return true;
        List<Things> out = leaf.outputs();
        if (!out.isEmpty() && out.stream().noneMatch(Known::knows)) return false;
        if (!leaf.inputs().stream().allMatch(Known::knows)) return false;
        List<Things> needs = leaf.catalysts();
        if (!needs.isEmpty() && needs.stream().noneMatch(Known::knows)) return false;
        if (leaf instanceof Page p && p.byHand()) return true;
        List<Things> makers = allMakers(leaf.kind()).toList();
        return makers.isEmpty() || makers.stream().anyMatch(Known::knows);
    }

    /** The pack's own pages, indexed by what they make and take. */
    private static final class Written implements Source {
        private final List<Alternative> alternatives;
        private final Map<PageKind, List<Page>> pages;
        private final Map<ResourceLocation, List<Things>> makers;
        private final List<Predicate<Leaf>> drops;
        private final Map<String, Map<PageKind, Collection<Leaf>>> making, using;

        Written(Writer w) {
            alternatives = List.copyOf(w.alternatives);
            pages = w.index.pages;
            makers = w.makers;
            drops = w.drops;
            making = w.index.making;
            using = w.index.using;
        }

        private Map<PageKind, Collection<Leaf>> found(Thing t, Look look) {
            return (look == Look.MAKING ? making : using).getOrDefault(t.key(), Map.of());
        }

        @Override
        public Collection<PageKind> kinds(@Nullable Thing t, Look look) { return t == null ? pages.keySet() : found(t, look).keySet(); }

        @Override
        public List<Leaf> leaves(PageKind kind, @Nullable Thing t, Look look) {
            return List.copyOf(t == null ? pages.getOrDefault(kind, List.of()) : found(t, look).getOrDefault(kind, List.of()));
        }

        @Override
        public List<Things> makers(PageKind kind) { return makers.getOrDefault(kind.id(), List.of()); }
    }
}

package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.FADED;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.GOLD;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.INK;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.PAPER_EDGE;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.PAPER_SHADE;

import com.cybersicilian.exile.rules.text.Search;
import com.cybersicilian.exile_core.bestiary.client.BestiaryPage.Hot;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import org.lwjgl.glfw.GLFW;

/**
 * The search line over a Ledger list, and its filters: a row of icons, each one click on and one click off, named on
 * hover with how many rows it keeps. Both act at once. Filters of one group add up (monsters or bosses) and groups narrow
 * each other (bosses still in progress); a filter that would keep every row, or none, is not shown. A list hands over its
 * rows each time it draws and lists what {@link #kept} gives back. Also holds how far each of the list's columns is
 * scrolled, since a new search starts at the top. It draws in the Ledger's ink unless a screen gives it its own
 * colours ({@link #inked}: the shop's dusk panel, #1752).
 */
public class ListSearch<T> {
    /** One filter: its group and id, the icon it shows, its name and the rows it keeps. */
    public record Filter<T>(String group, String id, ItemLike icon, Component name, Predicate<T> keeps) {
        String key() { return group + "/" + id; }
    }

    /**
     * The line's colours: typed text; the hint and the clear mark; the focused underline and a lit filter; the edges; a
     * filter's face.
     */
    public record Ink(int text, int faded, int lit, int edge, int shade) {
        /** Ink on the Ledger's paper. */
        public static final Ink LEDGER = new Ink(INK, FADED, GOLD, PAPER_EDGE, PAPER_SHADE);
    }

    private static final int CHIP = 13, LEAST_FIELD = 80;

    private final Component hint;
    private final Function<T, String> words;
    private final List<ListScroll> scrolls;
    private final Set<String> on = new HashSet<>();
    private Ink ink = Ink.LEDGER;
    private EditBox box;
    private boolean focusOnCreate;
    private String typed = "";
    private List<T> kept = List.of();
    /** Each row's words, put together once for each search. */
    private final Map<T, String> found = new IdentityHashMap<>();
    /** The filters on as one test, compiled when they change rather than per row (#3083); and what it was compiled from. */
    private Predicate<T> filtering = row -> true;
    private List<Filter<T>> compiledFrom;
    private int edits, compiledAt = -1;

    /** {@code words}: everything a row can be found by. {@code columns}: how many columns the list scrolls on their own. */
    public ListSearch(Component hint, Function<T, String> words, int columns) {
        this.hint = hint;
        this.words = words;
        scrolls = IntStream.range(0, columns).mapToObj(i -> new ListScroll()).toList();
    }

    public ListSearch(Function<T, String> words) { this(Component.translatable("exile_core.ledger.search"), words, 1); }

    public ListScroll scroll() { return scrolls.get(0); }

    /** Draws in {@code ink} from now on, for a screen that isn't the Ledger's paper; set it before the first draw. */
    public ListSearch<T> inked(Ink ink) {
        this.ink = java.util.Objects.requireNonNull(ink);
        return this;
    }

    ListScroll scroll(int column) { return scrolls.get(column); }

    /** The rows the search and the filters keep, in their own order. */
    public List<T> kept() { return kept; }

    /** Keep the query and selected filters, but release the model and any row predicates. */
    protected void discardResults() {
        kept = List.of();
        found.clear();
        filtering = row -> true;
        compiledFrom = null;
        compiledAt = -1;
    }

    /** Whether any filter is on. */
    protected boolean narrowing() { return !on.isEmpty(); }

    /** Whether anything is typed or any filter is on. */
    public boolean active() { return !typed.isBlank() || !on.isEmpty(); }

    /** Draws the line and the filters across {@code w} and sifts {@code all}; returns the y under them. */
    public int draw(GuiGraphics g, Font font, int x, int y, int w, List<T> all, List<Filter<T>> filters, Hot hot) {
        List<Filter<T>> useful = filters.stream().filter(f -> on.contains(f.key()) || splits(count(f, all), all)).toList();
        if (on.retainAll(useful.stream().map(Filter::key).collect(Collectors.toSet()))) edits++;
        int chips = useful.size() * CHIP;
        boolean beside = w - chips - 6 >= LEAST_FIELD;
        int field = beside && chips > 0 ? w - chips - 6 : w;
        line(g, font, x, y, field, hot);
        int cx = beside ? x + w - chips : x, cy = beside ? y - 2 : y + 13;
        for (Filter<T> f : useful) {
            chip(g, f, all, cx, cy, hot);
            cx += CHIP;
        }
        kept = sift(all, typed, predicate(filters));
        return y + (chips == 0 || beside ? 14 : 28);
    }

    /** A second surface can apply the same selection before the book draws its controls. */
    Predicate<T> predicate(List<Filter<T>> filters) {
        if (compiledAt != edits || compiledFrom != filters) {
            filtering = compile(filters);
            compiledAt = edits;
            compiledFrom = filters;
        }
        return filtering;
    }

    boolean selected(Filter<T> filter) { return on.contains(filter.key()); }

    protected int maxLength() { return 40; }

    /** The rows the words and the filters keep. */
    protected List<T> sift(List<T> all, String typed, Predicate<T> filters) {
        Search search = Search.of(typed);
        return all.stream().filter(row -> filters.test(row) && (search.empty() || search.finds(found.computeIfAbsent(row, words)))).toList();
    }

    /** How many rows a filter keeps; asked as each is drawn. */
    protected long count(Filter<T> f, List<T> all) { return all.stream().filter(f.keeps()).count(); }

    private void line(GuiGraphics g, Font font, int x, int y, int w, Hot hot) {
        if (box == null) {
            box = new EditBox(font, x, y, w - 10, 9, hint);
            box.setBordered(false);
            box.setTextShadow(false);
            box.setTextColor(ink.text());
            box.setMaxLength(maxLength());
            box.setHint(hint.copy().withStyle(s -> s.withColor(ink.faded() & 0xFFFFFF)));
            box.setValue(typed);
            if (focusOnCreate) box.setFocused(true);
            box.setResponder(q -> {
                if (!q.equals(typed)) changed();
                typed = q;
            });
        }
        box.setX(x);
        box.setY(y);
        box.setWidth(w - 10);
        box.render(g, 0, 0, 0f);
        g.fill(x, y + 9, x + w, y + 10, box.isFocused() ? ink.lit() : ink.edge());
        hot.add(x, y - 1, w - 10, 11, () -> focus(true), null);
        if (!active()) return;
        LedgerInk.text(g, font, Component.literal("×"), x + w - 7, y, ink.faded());
        hot.add(x + w - 9, y - 1, 9, 11, this::clear, List.of(Component.translatable("exile_core.ledger.search.clear")));
    }

    private void chip(GuiGraphics g, Filter<T> f, List<T> all, int x, int y, Hot hot) {
        boolean lit = on.contains(f.key());
        g.fill(x, y, x + CHIP - 1, y + CHIP - 1, lit ? ink.lit() : ink.edge());
        g.fill(x + 1, y + 1, x + CHIP - 2, y + CHIP - 2, ink.shade());
        g.pose().pushPose();
        g.pose().translate(x + 1, y + 1, 0);
        g.pose().scale(0.625f, 0.625f, 1f);
        g.renderItem(new ItemStack(f.icon()), 0, 0);
        g.pose().popPose();
        long n = count(f, all);
        hot.add(x, y, CHIP - 1, CHIP - 1, () -> toggle(f), List.of(f.name(), Component.literal(Long.toString(n)).withStyle(ChatFormatting.GRAY)));
    }

    private static boolean splits(long kept, List<?> all) { return kept > 0 && kept < all.size(); }

    /**
     * The filters on as one test: kept by at least one filter of every group that has one on. The same object until the
     * filters on change, so a list can tell a new set of filters by identity.
     */
    private Predicate<T> compile(List<Filter<T>> filters) {
        Map<String, List<Predicate<T>>> groups = new LinkedHashMap<>();
        for (Filter<T> f : filters) {
            if (on.contains(f.key())) groups.computeIfAbsent(f.group(), g -> new ArrayList<>()).add(f.keeps());
        }
        List<List<Predicate<T>>> asked = List.copyOf(groups.values());
        return row -> {
            for (List<Predicate<T>> group : asked) {
                boolean met = false;
                for (Predicate<T> keeps : group) {
                    if (keeps.test(row)) {
                        met = true;
                        break;
                    }
                }
                if (!met) return false;
            }
            return true;
        };
    }

    void toggle(Filter<T> f) {
        if (!on.remove(f.key())) on.add(f.key());
        changed();
    }

    boolean focused() { return box != null && box.isFocused(); }

    public String typed() { return typed; }

    /** Mirror typing from another widget without losing the selected filters. */
    void edit(String words) {
        if (words.equals(typed)) return;
        if (box != null) box.setValue(words);
        else {
            typed = words;
            changed();
        }
    }

    /** Start a fresh search, including when the book has not opened yet. */
    public void find(String words) {
        boolean filtered = narrowing();
        on.clear();
        if (!words.equals(typed)) edit(words);
        else if (filtered) changed();
    }

    private void clear() { find(""); }

    /** The words or the filters changed. */
    protected void changed() {
        edits++;
        scrolls.forEach(ListScroll::home);
        reread();
    }

    /** The rows' own words changed, so the search reads them again. */
    void reread() { found.clear(); }

    // ---- Input, from the screen it is on --------------------------------------------------------------------------------

    /** Whether what is typed goes to the line. */
    public void focus(boolean here) {
        if (box == null) focusOnCreate = here;
        else if (box.isFocused() != here) box.setFocused(here);
    }

    public boolean charTyped(char ch, int modifiers) { return box != null && box.charTyped(ch, modifiers); }

    /**
     * Keys go to the line while it is focused, so typing a letter never turns a page or closes the Ledger; Escape empties
     * the line first, and the up and down arrows stay the Ledger's. Control and F focuses it. True when the key was taken.
     */
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (box == null) return false;
        if (!box.isFocused()) {
            if (keyCode != GLFW.GLFW_KEY_F || !Screen.hasControlDown()) return false;
            focus(true);
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            if (typed.isEmpty()) return false;
            box.setValue("");
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_UP || keyCode == GLFW.GLFW_KEY_DOWN) return false;
        if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) focus(false);
        else box.keyPressed(keyCode, scanCode, modifiers);
        return true;
    }

    public boolean scrolled(double mx, double my, double dy) {
        for (ListScroll s : scrolls) if (s.scrolled(mx, my, dy)) return true;
        return false;
    }
}

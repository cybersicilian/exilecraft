package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.CataloguePage.tr;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.FADED;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.GOLD;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.INK;

import com.cybersicilian.exile_core.compat.jei.JeiHold;
import com.cybersicilian.exile_core.hints.client.HowToKey;
import com.cybersicilian.exile_core.recipes.ItemThing;
import com.cybersicilian.exile_core.recipes.Jotter;
import com.cybersicilian.exile_core.recipes.Leaf;
import com.cybersicilian.exile_core.recipes.PageKind;
import com.cybersicilian.exile_core.recipes.RecipeBook;
import com.cybersicilian.exile_core.recipes.RecipeBook.Look;
import com.cybersicilian.exile_core.recipes.Thing;
import com.cybersicilian.exile_core.recipes.Things;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.glfw.GLFW;

/**
 * The recipes that make a thing or use it, each pasted to the page on its own slip: alternate methods on the
 * left page, compatible stations across the right. A slip's margin lays its things out on the screen the Ledger was
 * opened over, keeps it as the way its thing is made, adds that thing to the Plan, and pins what the Plan then lacks to the
 * screen as a shopping list ({@link PinnedList}, #2555). Right click or Backspace goes back.
 */
final class RecipesPage extends ThingPage {
    private static final int HEAD = 22, KINDS = 20, PAD = 4, MARGIN = 12, LEAST = 44, GAP = 4, KEPT = 24;
    private static final long FILLS_MS = 500;

    /** What is open, and what was before it; kept for this connection, so the Ledger opens where it was left. */
    private static RecipeView view;
    private static final Deque<RecipeView> BACK = new ArrayDeque<>();

    /** A recipe's slip: where it is pasted and how much smaller it is drawn to fit ({@link #pageStarts} says the page). */
    private record Slip(Leaf leaf, int x, int y, int w, int h, float scale) {
        boolean in(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + h; }

        double lx(double mx) { return (mx - x - PAD) / scale; }

        double ly(double my) { return (my - y - PAD) / scale; }
    }

    private List<Slip> slips = new ArrayList<>();
    /** Where each page's slips start in {@link #slips}: pages fill in order, so a page's slips are one run. */
    private final IntArrayList pageStarts = new IntArrayList();
    private List<Leaf> laid;
    private int laidN, pages, firstColumn, laidFirstColumn;
    private final RecipeWindow methods = new RecipeWindow(), stations = new RecipeWindow();
    private RecipeView displayed;
    private PageKind lastOpen;
    /** The packing cursor, kept so newly read leaves are pasted after the last without laying the rest again. */
    private int curPage, curCol, curX, curY, curRow;
    /** The page geometry the slips were laid for; a change (a resize) lays them all again. */
    private int laidSide;
    private long laidCells;
    private int laidTop, laidHigh, laidWide, laidLx, laidRx;
    private LedgerCtx at;
    private final Map<Leaf, Leaf.Fill> fills = new HashMap<>();
    private long fillsRead;
    private int edition = -1;

    RecipesPage(LedgerScreen book) { super(book); }

    static boolean any() { return view != null; }

    static void disconnected() {
        view = null;
        BACK.clear();
    }

    void show(RecipeView v) {
        if (view != null && view.empty()) view = null;
        if (view != null) {
            BACK.push(view);
            if (BACK.size() > KEPT) BACK.removeLast();
        }
        view = v;
        laid = null;
    }

    /** Back to what was looked up before; false when there is nothing before. */
    boolean back() {
        if (BACK.isEmpty()) return false;
        view = BACK.pop();
        laid = null;
        return true;
    }

    // ---- writing it --------------------------------------------------------------------------------------------

    @Override
    protected void write(LedgerCtx c) {
        at = c;
        if (view == null) return;
        if (edition != RecipeBook.edition()) {
            edition = RecipeBook.edition();
            fills.clear();
            displayed = null;
        }
        if (view.thing != null && RecipeBook.hidden(view.thing)) {
            laid = null;
            pages = 0;
            backButton(c);
            displayed = null;
            c.wrap(tr(view.look == Look.USING ? "none.using" : "none.making"), c.lx(), c.top() + HEAD, FADED);
            return;
        }
        view.read();
        if (displayed != view) methods.reset();
        if (displayed != view || lastOpen != view.open) stations.reset();
        displayed = view;
        lastOpen = view.open;
        head(c);
        List<PageKind> kinds = view.shown();
        firstColumn = kinds.size() > 1 ? 1 : 0;
        if (!kinds.isEmpty() || view.searching()) kinds(c, kinds);
        if (view.open != null && kinds.contains(view.open)) makers(c);
        if (view.empty()) {
            laid = null;
            pages = 0;
            Component note = view.look == Look.MAKING && view.thing != null ? ItemThing.source(view.thing.stack()) : null;
            if (note == null) note = tr(view.look == Look.USING ? "none.using" : "none.making");
            c.wrap(note, c.lx(), c.top() + HEAD + KINDS + 4, FADED);
            return;
        }
        lay(c);
        if (Util.getMillis() - fillsRead > FILLS_MS) {
            fills.clear();
            fillsRead = Util.getMillis();
        }
        view.page = Math.min(view.page, Math.max(0, pages - 1));
        for (int i = pageStart(view.page), end = pageStart(view.page + 1); i < end; i++) slip(c, slips.get(i));
        if (pages > 1) foot(c);
    }

    private int backButton(LedgerCtx c) {
        int x = c.lx();
        if (!BACK.isEmpty()) {
            c.text(Component.literal("◀"), x, c.top() + 4, FADED);
            c.hot().add(x - 2, c.top(), 12, 16, this::back, List.of(tr("back")));
            x += 14;
        }
        return x;
    }

    private void head(LedgerCtx c) {
        int x = backButton(c);
        Component title = view.open == null ? tr("recipes") : view.open.title();
        int rx = c.lx() + LedgerCtx.w();
        int end = view.thing == null ? rx : rx - 36;
        if (JeiHold.waiting()) {
            end -= 24;
            LedgerInk.slip(c.g(), end, c.top(), 23, 17, false);
            c.text(Component.literal("JEI"), end + 3, c.top() + 4, INK);
            c.hot().add(end, c.top(), 23, 17, JeiHold::ask, List.of(tr("load_jei"), tr("load_jei_tip")));
        }
        if (view.thing == null) {
            label(c, title, x, c.top() + 4, end - x);
            return;
        }
        thing(c, view.thing, x + 1, c.top() + 1, List.of());
        label(c, view.thing.name(), x + 22, c.top() + 4, end - x - 25);
        way(c, Look.MAKING, rx - 36);
        way(c, Look.USING, rx - 18);
    }

    /** One of the two ways to look the thing up, the open one lit. */
    private void way(LedgerCtx c, Look look, int x) {
        boolean on = view.look == look;
        LedgerInk.slip(c.g(), x, c.top(), 17, 17, on);
        c.g().blitSprite(sprite(look == Look.MAKING ? "making" : "using"), x + 1, c.top() + 1, 15, 15);
        Thing t = view.thing;
        c.hot().add(x, c.top(), 17, 17, on ? null : () -> book.recipes(t, look),
                List.of(tr(look == Look.MAKING ? "making" : "using")));
    }

    static ResourceLocation sprite(String name) { return LedgerScreen.sprite("recipe/" + name); }

    private static void label(LedgerCtx c, Component title, int x, int y, int width) {
        Component shown = c.font().width(title) <= width ? title : Component.literal(
                c.font().plainSubstrByWidth(title.getString(), Math.max(0, width - c.font().width("…"))) + "…");
        c.text(shown, x, y, INK);
    }

    private void kinds(LedgerCtx c, List<PageKind> kinds) {
        int y = c.top() + HEAD, x = c.lx(), width = LedgerCtx.w();
        String count = kinds.isEmpty() && view.searching() ? tr("indexing").getString()
                : kinds.size() + (view.searching() ? "…" : "");
        label(c, tr(view.look == Look.USING ? "uses" : "methods"), x, y + 3, width - c.font().width(count) - 5);
        c.right(count, x + width, y + 3, FADED);
        if (firstColumn == 0) return;
        y += KINDS;
        methods.fit(kinds.size(), (c.bottom() - y - 14) / KINDS, kinds.indexOf(view.open));
        for (int i = methods.first(); i < methods.end(); i++, y += KINDS) {
            PageKind k = kinds.get(i);
            boolean selected = k.equals(view.open);
            boolean hover = c.mouseX() >= x && c.mouseX() < x + width && c.mouseY() >= y && c.mouseY() < y + CELL;
            if (selected || hover) LedgerInk.slip(c.g(), x, y, width, CELL, selected);
            k.icon().draw(c.g(), x + 2, y + 1);
            label(c, k.title(), x + 22, y + 5, width - 35);
            if (selected) c.right("▶", x + width - 3, y + 5, INK);
            c.hot().add(x, y, width, CELL, () -> view.open(k), List.of(k.title(), tr("methods_tip")));
        }
        if (methods.pages() > 1) {
            int mid = x + width / 2, bottom = c.bottom() - 9;
            String pos = methods.position();
            c.text(Component.literal(pos), mid - c.font().width(pos) / 2, bottom, FADED);
            arrows(c, methods, x, bottom - 4, width, "methods");
        }
    }

    private void arrows(LedgerCtx c, RecipeWindow window, int x, int y, int width, String what) {
        for (int direction : new int[]{-1, 1}) {
            int start = direction < 0 ? x : x + width - CELL;
            c.text(Component.literal(direction < 0 ? "◀" : "▶"), start + 5, y + 4, INK);
            c.hot().add(start, y, CELL, CELL, () -> window.turn(direction),
                    List.of(tr(direction < 0 ? "previous_choices" : "next_choices", tr(what))));
        }
    }

    /** What the open kind is made at. Click its title for every recipe of the kind. */
    private void makers(LedgerCtx c) {
        PageKind k = view.open;
        List<Things> makers = RecipeBook.makers(k);
        int width = LedgerCtx.w(), fit = width / CELL, x = c.rx() + 1;
        stations.fit(makers.size(), makers.size() > fit ? fit - 2 : fit, -1);
        if (stations.pages() > 1) {
            arrows(c, stations, c.rx(), c.top() + HEAD, width, "stations");
            x += CELL;
            String pos = stations.position();
            c.right(pos, c.rx() + width, c.top() + 4, FADED);
            width -= c.font().width(pos) + 6;
        }
        label(c, k.title(), c.rx(), c.top() + 4, width);
        c.hot().add(c.rx(), c.top() + 2, width, 12, view.thing == null ? null : () -> book.recipes(List.of(k)),
                view.thing == null ? List.of(k.title()) : List.of(k.title(), tr("all_of_kind")));
        for (int i = stations.first(); i < stations.end(); i++) {
            Thing maker = makers.get(i).first();
            thing(c, maker, x, c.top() + HEAD, List.of());
            net.minecraft.world.item.ItemStack at = maker.stack();
            if (HowToKey.hasItemScene(at)) {   // the station has Ponder scenes: a ▶ on its corner plays them
                c.g().drawString(c.font(), "▶", x + 11, c.top() + HEAD + 9, LedgerScreen.RED_INK, false);
                c.hot().add(x + 10, c.top() + HEAD + 8, 7, 9,
                        new WatchMark(LedgerFilm.Request.station(BuiltInRegistries.ITEM.getKey(at.getItem()))),
                        List.of(Component.translatable("exile_core.ledger.processes.watch"),
                                Component.translatable("exile_core.ledger.processes.watch_tip")));
            }
            x += CELL;
        }
    }

    /**
     * Pastes the slips in rows down each column in turn. Only what has been read since is added, from the kept cursor
     * (#3087); a new list of leaves, a shorter one, or a change of page geometry lays them all from the start.
     */
    private void lay(LedgerCtx c) {
        List<Leaf> leaves = view.leaves();
        int top = c.top() + HEAD + KINDS, high = c.bottom() - 12 - top, wide = LedgerCtx.w(), lx = c.lx(), rx = c.rx();
        // A different bench or a newly unlocked cell can change the size of an existing recipe slip.
        var bench = LedgerRecipes.targetGrid();
        int side = bench == null ? 0 : bench.size();
        long cells = bench == null ? 0 : bench.usableCells();
        if (firstColumn != laidFirstColumn || side != laidSide || cells != laidCells || laid != leaves || leaves.size() < laidN
                || top != laidTop || high != laidHigh || wide != laidWide || lx != laidLx || rx != laidRx) {
            laid = leaves;
            laidN = 0;
            slips = new ArrayList<>();
            pageStarts.clear();
            pageStarts.add(0);
            pages = 1;
            curPage = curX = curY = curRow = 0;
            curCol = laidFirstColumn = firstColumn;
            laidSide = side;
            laidCells = cells;
            laidTop = top;
            laidHigh = high;
            laidWide = wide;
            laidLx = lx;
            laidRx = rx;
        }
        for (int i = laidN; i < leaves.size(); i++) {
            Leaf leaf = leaves.get(i);
            int width = leaf.width(), height = leaf.height();
            float scale = Math.min(1f, Math.min((wide - 2 * PAD - MARGIN) / (float) width, (high - 2 * PAD) / (float) height));
            int w = (int) Math.ceil(width * scale) + 2 * PAD + MARGIN, h = Math.max(LEAST, (int) Math.ceil(height * scale) + 2 * PAD);
            if (curX > 0 && curX + w > wide) {
                curY += curRow + GAP;
                curX = curRow = 0;
            }
            if (curY > 0 && curY + h > high) {
                curX = curY = curRow = 0;
                if (++curCol > 1) {
                    curCol = firstColumn;
                    curPage++;
                    pageStarts.add(slips.size());
                }
            }
            slips.add(new Slip(leaf, (curCol == 0 ? lx : rx) + curX, top + curY, w, h, scale));
            curX += w + GAP;
            curRow = Math.max(curRow, h);
        }
        pages = curPage + 1;
        laidN = leaves.size();
    }

    /** The index of page {@code page}'s first slip; past the last page, the end of the slips. */
    private int pageStart(int page) {
        return page < 0 ? 0 : page < pageStarts.size() ? pageStarts.getInt(page) : slips.size();
    }

    private void slip(LedgerCtx c, Slip s) {
        boolean discovered = RecipeBook.shows(s.leaf);
        LedgerInk.slip(c.g(), s.x, s.y, s.w, s.h, discovered && Jotter.chosen(s.leaf));
        c.g().pose().pushPose();
        c.g().pose().translate(s.x + PAD, s.y + PAD, 0);
        c.g().pose().scale(s.scale, s.scale, 1f);
        try {
            s.leaf.draw(c.g(), c.font(), (int) s.lx(c.mouseX()), (int) s.ly(c.mouseY()));
            Leaf.Fill fill = discovered ? fill(s.leaf) : null;
            if (fill != null && hovered(c, s, 0)) fill.mark(c.g(), (int) s.lx(c.mouseX()), (int) s.ly(c.mouseY()));
        } finally {
            c.g().pose().popPose();
        }
        if (discovered) margin(c, s);
        else button(c, "fill_off", s.x + s.w - MARGIN + 1, s.y + 3, null, List.of(tr("preview_only")));
    }

    private static boolean hovered(LedgerCtx c, Slip s, int i) {
        int x = s.x + s.w - MARGIN, y = s.y + 3 + i * 10;
        return c.mouseX() >= x && c.mouseX() < x + 10 && c.mouseY() >= y && c.mouseY() < y + 10;
    }

    @Nullable
    private Leaf.Fill fill(Leaf leaf) {
        if (!(book.parent() instanceof AbstractContainerScreen<?> screen)) return null;
        return fills.computeIfAbsent(leaf, l -> RecipeBook.fill(screen, l));
    }

    /** The slip's margin: lay it out, keep it as the way, put it on the Plan, pin what it lacks. */
    private void margin(LedgerCtx c, Slip s) {
        Leaf.Fill fill = fill(s.leaf);
        int x = s.x + s.w - MARGIN + 1, y = s.y + 3;
        if (fill != null) {
            List<Component> tip = new ArrayList<>();
            tip.add(tr("fill"));
            if (fill.ready()) tip.add(tr("fill.most").withStyle(ChatFormatting.GRAY));
            fill.why().forEach(w -> tip.add(w.copy().withStyle(ChatFormatting.RED)));
            button(c, fill.ready() ? "fill" : "fill_off", x, y, fill.ready() ? () -> fill(fill) : null, tip);
        }
        if (!s.leaf.plans()) return;
        button(c, Jotter.chosen(s.leaf) ? "way_on" : "way", x, y + 10, () -> Jotter.choose(s.leaf), List.of(tr(Jotter.chosen(s.leaf) ? "way.chosen" : "way")));
        Things out = s.leaf.outputs().stream().map(Things::discovered).filter(o -> !o.isEmpty()).findFirst().orElse(null);
        if (out == null) return;
        button(c, "plan", x, y + 20, () -> plan(s.leaf, out), List.of(tr("plan.add")));
        boolean pinned = Jotter.pinned() && Jotter.goalFor(out.first()) > 0;
        button(c, pinned ? "pin_on" : "pin", x, y + 30, pinned ? () -> Jotter.pin(false) : () -> {
            if (Jotter.goalFor(out.first()) <= 0) plan(s.leaf, out);
            Jotter.pin(true);
        }, List.of(tr(pinned ? "plan.unpin" : "plan.pin_recipe")));
    }

    /** Keeps the slip as the way its thing is made and puts one batch more of it on the Plan. */
    private static void plan(Leaf leaf, Things out) {
        if (!Jotter.chosen(leaf)) Jotter.choose(leaf);
        Jotter.goal(out.first(), Jotter.goalFor(out.first()) + Math.max(1, out.amount()));
    }

    private static void button(LedgerCtx c, String sprite, int x, int y, @Nullable Runnable click, List<Component> tip) {
        c.g().blitSprite(sprite(sprite), x, y, 9, 9);
        c.hot().add(x - 1, y - 1, 10, 10, click, tip);
    }

    /** Back on the screen the Ledger came from, with the things laid out. */
    private void fill(Leaf.Fill fill) {
        boolean most = Screen.hasShiftDown();
        book.onClose();
        fill.go(most);
    }

    private void foot(LedgerCtx c) {
        int y = c.bottom() - 9;
        String n = (view.page + 1) + " / " + pages;
        int mid = c.rx() + LedgerCtx.w() / 2;
        c.text(Component.literal(n), mid - c.font().width(n) / 2, y, FADED);
        c.text(Component.literal("◀"), mid - 40, y, view.page > 0 ? GOLD : FADED);
        c.text(Component.literal("▶"), mid + 32, y, view.page < pages - 1 ? GOLD : FADED);
        c.hot().add(mid - 44, y - 2, 16, 12, () -> turn(-1), null);
        c.hot().add(mid + 28, y - 2, 16, 12, () -> turn(1), null);
    }

    private void turn(int by) { view.page = Math.floorMod(view.page + by, Math.max(1, pages)); }

    // ---- the mouse and the keys --------------------------------------------------------------------------------

    @Nullable
    private Slip slipAt(double mx, double my) {
        if (view == null || laid == null || laid != view.leaves()) return null;
        for (int i = pageStart(view.page), end = pageStart(view.page + 1); i < end; i++) {
            Slip s = slips.get(i);
            if (s.in(mx, my) && mx < s.x + s.w - MARGIN) return s;
        }
        return null;
    }

    @Override
    Thing under(double mx, double my) {
        Thing t = super.under(mx, my);
        if (t != null) return t;
        Slip s = slipAt(mx, my);
        Leaf.Spot spot = s == null ? null : s.leaf.at(s.lx(mx), s.ly(my));
        return spot == null ? null : spot.thing();
    }

    @Override
    boolean clicked(double mx, double my, int button) {
        Slip s = slipAt(mx, my);
        Leaf.Spot spot = s == null ? null : s.leaf.at(s.lx(mx), s.ly(my));
        if (s != null && spot == null && s.leaf.clicked(s.lx(mx), s.ly(my), button)) return true;
        if (super.clicked(mx, my, button)) return true;
        return button == 1 && back();
    }

    @Override
    boolean scrolled(double mx, double my, double dy) {
        Slip s = slipAt(mx, my);
        if (s != null && s.leaf.scrolled(s.lx(mx), s.ly(my), dy)) return true;
        if (at != null && displayed == view && view != null && my >= at.top() + HEAD && my < at.bottom()) {
            int by = dy < 0 ? 1 : -1;
            if (firstColumn == 1 && mx >= at.lx() && mx < at.lx() + LedgerCtx.w()) return select(by);
            if (mx >= at.rx() && mx < at.rx() + LedgerCtx.w() && my < at.top() + HEAD + KINDS && stations.pages() > 1) {
                stations.turn(by);
                return true;
            }
        }
        if (pages > 1) {
            turn(dy < 0 ? 1 : -1);
            return true;
        }
        return false;
    }

    private boolean select(int by) {
        List<PageKind> kinds = view.shown();
        if (kinds.size() < 2) return false;
        view.open(kinds.get(Math.floorMod(kinds.indexOf(view.open) + by, kinds.size())));
        return true;
    }

    @Override
    boolean key(int keyCode, int scanCode, double mx, double my) {
        if (view != null && (keyCode == GLFW.GLFW_KEY_UP || keyCode == GLFW.GLFW_KEY_DOWN)
                && select(keyCode == GLFW.GLFW_KEY_DOWN ? 1 : -1)) return true;
        return keyCode == GLFW.GLFW_KEY_BACKSPACE ? back() : super.key(keyCode, scanCode, mx, my);
    }

    @Override
    boolean tip(GuiGraphics g, Font font, double mx, double my, int x, int y) {
        if (super.tip(g, font, mx, my, x, y)) return true;
        Slip s = slipAt(mx, my);
        if (s == null) return false;
        s.leaf.tip(g, font, (int) s.lx(mx), (int) s.ly(my), x, y);
        return s.leaf.at(s.lx(mx), s.ly(my)) != null;
    }
}

package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.CataloguePage.tr;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.FADED;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.INK;

import com.cybersicilian.exile.rules.units.PhysicalUnits;
import com.cybersicilian.exile_core.recipes.Jotter;
import com.cybersicilian.exile_core.recipes.Leaf;
import com.cybersicilian.exile_core.recipes.RecipeBook;
import com.cybersicilian.exile_core.recipes.Thing;
import com.cybersicilian.exile_core.storage.nearby.NearbyStorage;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.minecraft.Util;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * What making a list of things takes: on the left each goal and, under it, what it is made of, down to what has to be
 * gathered; on the right all there is to gather and what would be left over. What is carried or lies in storage nearby is
 * counted first. The wheel over a goal, or its arrows, change how many; a way is chosen on the recipe's own slip, and a
 * thing only one recipe makes is made by it. Under them, the prices on the slips carried ({@link PriceNews}, #2125).
 */
final class PlanPage extends ThingPage {
    private static final int ROW = 18, STEP = 10, LOOK_MS = 2000;

    private final ListScroll rows = new ListScroll(), gather = new ListScroll();
    private final PlanSheet sheet = new PlanSheet();
    private final PriceNews news = new PriceNews();
    private long asked;
    private final List<int[]> goalRows = new ArrayList<>();

    PlanPage(LedgerScreen book) { super(book); }

    @Override
    protected void write(LedgerCtx c) {
        if (Util.getMillis() - asked > LOOK_MS) {
            asked = Util.getMillis();
            PacketDistributor.sendToServer(new NearbyStorage.Look());
        }
        sheet.work(store());
        List<PlanSheet.Row> written = sheet.rows();
        c.header(tr("plan"), c.lx());
        patterns(c, written);
        pin(c);
        goalRows.clear();
        int y = c.top() + 20, w = LedgerCtx.w();
        List<PriceNews.Line> prices = PriceNews.lines();
        if (Jotter.goals().isEmpty()) {
            c.wrap(tr("plan.none"), c.lx(), y, FADED);
            news.draw(this, c, prices, c.top(), c.bottom());
            return;
        }
        int fit = (c.bottom() - y) / ROW, from = rows.from(written.size(), fit, c.lx(), y, w, c.bottom() - y);
        for (int i = from; i < Math.min(written.size(), from + fit); i++, y += ROW) row(c, written.get(i), i, y);

        int high = c.bottom() - c.top();
        y = list(c, tr("plan.gather"), sheet.plan().gather(), c.top(), c.top() + high * (prices.isEmpty() ? 2 : 1) / 3, true);
        y = list(c, tr("plan.spare"), sheet.plan().spare(), y, prices.isEmpty() ? c.bottom() : c.top() + high * 2 / 3, false);
        news.draw(this, c, prices, y, c.bottom());
    }

    /** The pin by the title: what the Plan still lacks, pinned to the screen as a shopping list ({@link PinnedList}), or not. */
    private void pin(LedgerCtx c) {
        if (Jotter.goals().isEmpty() && !Jotter.pinned()) return;
        boolean on = Jotter.pinned();
        int x = c.lx() + LedgerCtx.w() - (book.parent() instanceof AbstractContainerScreen<?> ? 26 : 12);
        c.g().blitSprite(RecipesPage.sprite(on ? "pin_on" : "pin"), x, c.top() + 4, 9, 9);
        c.hot().add(x - 2, c.top() + 2, 13, 13, () -> Jotter.pin(!on), List.of(tr(on ? "plan.unpin" : "plan.pin")));
    }

    /** Over a terminal that makes patterns, all the Plan's at one click. */
    private void patterns(LedgerCtx c, List<PlanSheet.Row> written) {
        if (!(book.parent() instanceof AbstractContainerScreen<?> screen) || written.isEmpty()) return;
        List<Leaf> ways = written.stream().map(r -> r.line().way()).filter(Objects::nonNull).map(w -> sheet.leaf(w.id())).filter(Objects::nonNull).distinct().toList();
        Runnable make = RecipeBook.patterns(screen, ways);
        if (make == null) return;
        int x = c.lx() + LedgerCtx.w() - 12;
        c.g().blitSprite(RecipesPage.sprite("fill"), x, c.top() + 4, 9, 9);
        c.hot().add(x - 2, c.top() + 2, 13, 13, () -> {
            book.onClose();
            make.run();
        }, List.of(tr("plan.patterns")));
    }

    private void row(LedgerCtx c, PlanSheet.Row r, int at, int y) {
        Thing t = sheet.named(r.line().thing());
        if (t == null) return;
        int x = c.lx() + Math.min(8, r.depth()) * STEP, end = c.lx() + LedgerCtx.w();
        thing(c, t, x + 1, y + 1, List.of());
        String n = amount(t, r.line().need());
        c.text(Component.literal(n), x + 21, y + 5, r.line().stored() >= r.line().need() ? FADED : INK);
        x += 24 + c.font().width(n);
        Leaf leaf = r.line().way() == null ? null : sheet.leaf(r.line().way().id());
        int right = r.goal() ? end - 34 : end - 2;
        if (leaf != null) {
            leaf.kind().icon().draw(c.g(), x, y + 1);
            String times = "×" + r.line().batches();
            c.text(Component.literal(times), x + 18, y + 5, FADED);
            x += 22 + c.font().width(times);
        }
        c.text(Component.literal(c.font().plainSubstrByWidth(t.name().getString(), Math.max(0, right - x))), x, y + 5, r.line().stored() >= r.line().need() ? FADED : INK);
        if (!r.goal()) return;
        goalRows.add(new int[] {y, at});
        c.text(Component.literal("−"), end - 30, y + 5, FADED);
        c.hot().add(end - 32, y + 2, 10, 14, () -> change(t, -1), List.of(tr("plan.less")));
        c.text(Component.literal("+"), end - 19, y + 5, FADED);
        c.hot().add(end - 21, y + 2, 10, 14, () -> change(t, 1), List.of(tr("plan.more")));
        c.text(Component.literal("×"), end - 8, y + 5, FADED);
        c.hot().add(end - 10, y + 2, 10, 14, () -> Jotter.goal(t, 0), List.of(tr("plan.off")));
    }

    private static void change(Thing t, int by) {
        Jotter.goal(t, Math.max(1, Jotter.goalFor(t) + by * (Screen.hasShiftDown() ? 16L : 1L)));
    }

    private static String amount(Thing t, long n) {
        return t.fluid().isEmpty() ? Thing.short_(n) : PhysicalUnits.fluid(n);
    }

    /** A headed grid of things and how many of each. */
    private int list(LedgerCtx c, Component title, Map<String, Long> what, int y, int until, boolean scrolls) {
        if (what.isEmpty()) return y;
        List<Thing> all = what.entrySet().stream().filter(e -> sheet.names(e.getKey())).map(e -> sheet.named(e.getKey()).times(e.getValue())).toList();
        c.header(title, c.rx(), y);
        int cols = LedgerCtx.w() / CELL, high = Math.min(until - y - 20, (all.size() + cols - 1) / cols * CELL);
        grid(c, all, c.rx(), y + 20, LedgerCtx.w(), high, scrolls ? gather : new ListScroll());
        return y + 26 + high;
    }

    @Override
    boolean scrolled(double mx, double my, double dy) {
        for (int[] g : goalRows) {
            Thing t = my >= g[0] && my < g[0] + ROW ? under(mx, my) : null;
            if (t != null && Jotter.goalFor(t) > 0) {
                change(t, (int) Math.signum(dy));
                return true;
            }
        }
        return rows.scrolled(mx, my, dy) || gather.scrolled(mx, my, dy) || news.scrolled(mx, my, dy);
    }
}

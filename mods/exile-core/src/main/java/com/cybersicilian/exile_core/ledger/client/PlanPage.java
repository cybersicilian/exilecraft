package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.CataloguePage.tr;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.FADED;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.INK;

import com.cybersicilian.exile.rules.recipes.Plan;
import com.cybersicilian.exile_core.recipes.Jotter;
import com.cybersicilian.exile_core.recipes.Leaf;
import com.cybersicilian.exile_core.recipes.RecipeBook;
import com.cybersicilian.exile_core.recipes.Thing;
import com.cybersicilian.exile_core.recipes.Things;
import com.cybersicilian.exile_core.storage.nearby.NearbyStorage;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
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
 * thing only one recipe makes is made by it.
 */
final class PlanPage extends ThingPage {
    private static final int ROW = 18, STEP = 10, LOOK_MS = 2000;

    /** One row of the left page: a thing at its depth, and whether it is a goal itself. */
    private record Row(Plan.Line line, int depth, boolean goal) {}

    private final ListScroll rows = new ListScroll(), gather = new ListScroll();
    private Plan.Result plan;
    private List<Row> written = List.of();
    private int edition = -1, pagesRead = -1;
    private Map<String, Long> store = Map.of();
    private long asked;
    /** Each thing named on the Plan, and the ways found for it. */
    private final Map<String, Thing> named = new HashMap<>();
    private final Map<String, Plan.Way> ways = new HashMap<>();
    private final Map<String, Leaf> leaves = new HashMap<>();
    private final List<int[]> goalRows = new ArrayList<>();

    PlanPage(LedgerScreen book) { super(book); }

    @Override
    protected void write(LedgerCtx c) {
        if (Util.getMillis() - asked > LOOK_MS) {
            asked = Util.getMillis();
            PacketDistributor.sendToServer(new NearbyStorage.Look());
        }
        work();
        c.header(tr("plan"), c.lx());
        patterns(c);
        goalRows.clear();
        int y = c.top() + 20, w = LedgerCtx.w();
        if (Jotter.goals().isEmpty()) {
            c.wrap(tr("plan.none"), c.lx(), y, FADED);
            return;
        }
        int fit = (c.bottom() - y) / ROW, from = rows.from(written.size(), fit, c.lx(), y, w, c.bottom() - y);
        for (int i = from; i < Math.min(written.size(), from + fit); i++, y += ROW) row(c, written.get(i), y);

        y = list(c, tr("plan.gather"), plan.gather(), c.top(), (c.bottom() - c.top()) * 2 / 3, true);
        list(c, tr("plan.spare"), plan.spare(), y, c.bottom(), false);
    }

    /** Over a terminal that makes patterns, all the Plan's at one click. */
    private void patterns(LedgerCtx c) {
        if (!(book.parent() instanceof AbstractContainerScreen<?> screen) || written.isEmpty()) return;
        List<Leaf> ways = written.stream().map(r -> r.line.way()).filter(Objects::nonNull).map(w -> leaves.get(w.id())).filter(Objects::nonNull).distinct().toList();
        Runnable make = RecipeBook.patterns(screen, ways);
        if (make == null) return;
        int x = c.lx() + LedgerCtx.w() - 12;
        c.g().blitSprite(RecipesPage.sprite("fill"), x, c.top() + 4, 9, 9);
        c.hot().add(x - 2, c.top() + 2, 13, 13, () -> {
            book.onClose();
            make.run();
        }, List.of(tr("plan.patterns")));
    }

    private void row(LedgerCtx c, Row r, int y) {
        Thing t = named.get(r.line.thing());
        if (t == null) return;
        int x = c.lx() + Math.min(8, r.depth) * STEP, end = c.lx() + LedgerCtx.w();
        thing(c, t, x + 1, y + 1, List.of());
        String n = amount(t, r.line.need());
        c.text(Component.literal(n), x + 21, y + 5, r.line.stored() >= r.line.need() ? FADED : INK);
        x += 24 + c.font().width(n);
        Leaf leaf = r.line.way() == null ? null : leaves.get(r.line.way().id());
        int right = r.goal ? end - 34 : end - 2;
        if (leaf != null) {
            leaf.kind().icon().draw(c.g(), x, y + 1);
            String times = "×" + r.line.batches();
            c.text(Component.literal(times), x + 18, y + 5, FADED);
            x += 22 + c.font().width(times);
        }
        c.text(Component.literal(c.font().plainSubstrByWidth(t.name().getString(), Math.max(0, right - x))), x, y + 5, r.line.stored() >= r.line.need() ? FADED : INK);
        if (!r.goal) return;
        goalRows.add(new int[] {y, written.indexOf(r)});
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
        return t.fluid().isEmpty() ? Thing.short_(n) : n >= 1000 ? String.format("%.1f B", n / 1000.0) : n + " mB";
    }

    /** A headed grid of things and how many of each. */
    private int list(LedgerCtx c, Component title, Map<String, Long> what, int y, int until, boolean scrolls) {
        if (what.isEmpty()) return y;
        List<Thing> all = what.entrySet().stream().filter(e -> named.containsKey(e.getKey())).map(e -> named.get(e.getKey()).times(e.getValue())).toList();
        c.header(title, c.rx(), y);
        int cols = LedgerCtx.w() / CELL, high = Math.min(until - y - 20, (all.size() + cols - 1) / cols * CELL);
        grid(c, all, c.rx(), y + 20, LedgerCtx.w(), high, scrolls ? gather : new ListScroll());
        return y + 26 + high;
    }

    // ---- working it out ----------------------------------------------------------------------------------------

    private void work() {
        Map<String, Long> have = store();
        if (plan != null && edition == Jotter.edition() && pagesRead == RecipeBook.edition() && have.equals(store)) return;
        if (pagesRead != RecipeBook.edition() || edition != Jotter.edition()) {
            ways.clear();
            leaves.clear();
        }
        edition = Jotter.edition();
        pagesRead = RecipeBook.edition();
        store = have;
        List<Plan.Goal> goals = new ArrayList<>();
        for (Jotter.Goal g : Jotter.goals()) {
            named.put(g.thing().key(), g.thing().times(1));
            goals.add(new Plan.Goal(g.thing().key(), g.amount()));
        }
        plan = Plan.work(goals, this::way, have);
        List<Row> out = new ArrayList<>();
        plan.goals().forEach(l -> flatten(out, l, 0));
        written = out;
    }

    private static void flatten(List<Row> to, Plan.Line line, int depth) {
        to.add(new Row(line, depth, depth == 0));
        line.under().forEach(l -> flatten(to, l, depth + 1));
    }

    /** The way chosen for a thing, or the only one there is. */
    private Plan.Way way(String key) {
        if (ways.containsKey(key)) return ways.get(key);
        Thing t = named.get(key);
        Leaf leaf = null;
        Jotter.Way chosen = Jotter.way(key);
        if (t != null && chosen != null) leaf = RecipeBook.find(t, chosen.kind(), chosen.id());
        if (t != null && leaf == null && chosen == null) {
            List<Leaf> all = RecipeBook.ways(t);
            if (all.size() == 1) leaf = all.get(0);
        }
        Plan.Way way = leaf == null ? null : way(leaf);
        ways.put(key, way);
        return way;
    }

    private Plan.Way way(Leaf leaf) {
        String id = leaf.kind().id() + " " + leaf.id();
        leaves.put(id, leaf);
        List<Plan.Part> in = new ArrayList<>();
        for (Things i : leaf.inputs()) {
            if (i.isEmpty()) continue;
            i.options().forEach(this::name);
            in.add(new Plan.Part(i.options().stream().map(Thing::key).toList(), i.amount()));
        }
        Map<String, Long> out = new LinkedHashMap<>();
        for (Things o : leaf.outputs()) {
            if (o.isEmpty()) continue;
            name(o.first());
            out.merge(o.first().key(), o.amount(), Long::sum);
        }
        return new Plan.Way(id, in, out);
    }

    private void name(Thing t) { named.putIfAbsent(t.key(), t.times(1)); }

    @Override
    boolean scrolled(double mx, double my, double dy) {
        for (int[] g : goalRows) {
            Thing t = my >= g[0] && my < g[0] + ROW ? under(mx, my) : null;
            if (t != null && Jotter.goalFor(t) > 0) {
                change(t, (int) Math.signum(dy));
                return true;
            }
        }
        return rows.scrolled(mx, my, dy) || gather.scrolled(mx, my, dy);
    }
}

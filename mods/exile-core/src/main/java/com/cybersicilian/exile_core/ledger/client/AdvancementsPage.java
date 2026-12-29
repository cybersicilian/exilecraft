package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;
import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.w;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.BRASS_DARK;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.FADED;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.INK;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.RED_INK;

import com.cybersicilian.exile_core.ledger.client.ProgressIndex.Role;
import com.cybersicilian.exile_core.mixin.ClientAdvancementsAccessor;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementNode;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.advancements.CriterionProgress;
import net.minecraft.advancements.DisplayInfo;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientAdvancements;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** The Diary's field notes and facing chart. Only write down what the server has revealed. */
final class AdvancementsPage {
    private static final int TAB_ROW = 17, LINE = 12;
    private static final String CRITERION = "betteradvancements.criterion.";

    record Step(AdvancementNode node, DisplayInfo display, boolean earned, Role role) {
        Component state() { return tr(earned ? "advancements.earned" : "advancements.todo"); }
    }
    record Tab(AdvancementNode root, ProgressIndex.Entry entry, DisplayInfo display, int earned, int total) {}

    final ChartCamera camera = new ChartCamera();
    private final AdvancementChart chart = new AdvancementChart(camera);
    private final AdvancementRecipes recipes = new AdvancementRecipes();
    private final ListScroll index = new ListScroll(), notes = new ListScroll();
    @Nullable private String openRoot;
    @Nullable private AdvancementNode picked, reading, chapter;
    private boolean focus;
    private int left, top, split, bottom;

    void draw(LedgerCtx c) {
        List<Tab> tabs = tabs();
        Tab open = tabs.stream().filter(t -> t.root().holder().id().toString().equals(openRoot)).findFirst()
                .orElseGet(() -> latestAct(tabs));
        c.header(tr("tab.tree"), c.lx());
        if (open == null) {
            c.wrap(tr("advancements.none"), c.lx(), c.top() + 22, INK);
            camera.cancel();
            chapter = reading = picked = null;
            return;
        }
        if (chapter != open.root()) {
            chapter = open.root();
            follow();
        }
        List<Step> steps = new ArrayList<>(open.total() + 1);
        collect(open.root(), open.entry(), progress(), steps);
        Step suggested = suggested(open, steps);
        Step selected = picked == null ? suggested
                : steps.stream().filter(s -> s.node() == picked).findFirst().orElse(suggested);
        if (reading != selected.node()) {
            reading = selected.node();
            notes.home();
            focus = true;
        }
        left = c.lx();
        top = c.top();
        bottom = c.bottom();
        split = contents(c, tabs, open);
        detail(c, selected);
        int foot = camera.overview() ? c.bottom() : recipes.draw(c, selected.node().holder().id());
        chart.draw(c, open, steps, selected, suggested, foot, focus, this::follow, this::locate);
        focus = false;
    }

    private void locate() {
        camera.overview(false);
        focus = true;
    }

    private void follow() {
        picked = null;
        locate();
    }

    boolean release(double x, double y) {
        return camera.release(x, y, () -> {
            Step hit = chart.at(x, y);
            if (hit != null) {
                picked = hit.node();
                locate();
            }
        });
    }

    boolean scroll(double x, double y, double dy) {
        if (chapter == null) return false;
        if (camera.contains(x, y)) {
            if (dy < 0) camera.overview(true);
            if (dy > 0 && camera.overview()) locate();
            return true;
        }
        if (x < left || x >= left + w() || y < top || y >= bottom) return false;
        (y < split ? index : notes).scrolled(x, y, dy);
        return true;
    }

    /** Keep room for the entry even after all 32 roots have been found. */
    private int contents(LedgerCtx c, List<Tab> tabs, Tab open) {
        int rows = Math.min(tabs.size(), Math.clamp((bottom - top - 190) / TAB_ROW, 3, 6));
        int end = top + 23 + rows * TAB_ROW;
        if (focus) index.reveal(tabs.indexOf(open), rows);
        int first = index.from(tabs.size(), rows, left, top, w(), end - top);
        if (tabs.size() > rows) {
            c.right((first + 1) + "–" + (first + rows) + " / " + tabs.size(), left + w() - 50, top + 2, BRASS_DARK);
            index.arrows(c.g(), c.font(), left + w() - 39, top + 2, rows, c.hot());
        }
        for (int i = 0; i < rows; i++) {
            Tab t = tabs.get(first + i);
            int y = top + 20 + i * TAB_ROW;
            boolean on = t == open;
            if (on) AdvancementChart.ribbon(c.g(), left, y, w(), TAB_ROW - 1);
            LedgerInk.smallItem(c.g(), t.display().getIcon(), left + 5, y + 4);
            Component name = t.display().getTitle();
            c.text(fit(c, name, w() - 118), left + 18, y + 4, on ? LedgerScreen.PAPER : INK);
            int right = left + w() - 10;
            if (t.total() > 0) {
                LedgerInk.bar(c.g(), right - 84, y + 5, 40, 6, t.earned() / (float) t.total(), on ? INK : RED_INK);
                c.right(t.earned() + "/" + t.total(), right, y + 4, on ? LedgerScreen.PAPER : BRASS_DARK);
            }
            c.hot().add(left, y, w(), TAB_ROW, () -> {
                openRoot = t.root().holder().id().toString();
                follow();
            }, List.of(name, t.display().getDescription()));
        }
        return end;
    }

    static Component fit(LedgerCtx c, Component text, int space) {
        String words = text.getString();
        return Component.literal(c.font().width(words) <= space ? words
                : c.font().plainSubstrByWidth(words, space - c.font().width("…")) + "…");
    }

    private record Line(FormattedCharSequence words, @Nullable Boolean tick) {}

    private void detail(LedgerCtx c, Step s) {
        int y = split + 4;
        var g = c.g();
        g.blitSprite(LedgerScreen.sprite("flourish"), left, y, w(), 5);
        y += 10;
        AdvancementChart.seal(g, left + 13, y + 11, s.earned());
        g.renderItem(s.display().getIcon(), left + 5, y + 3);
        c.text(fit(c, s.display().getTitle(), w() - 35), left + 33, y, INK);
        AdvancementChart.badge(g, s.role(), left + 37, y + 16);
        c.text(AdvancementChart.label(s.role()).copy().append(" · ").append(s.state()), left + 45, y + 12, RED_INK);
        c.hot().add(left, y - 2, w(), 27, this::locate, List.of(s.display().getTitle(), tr("advancements.return")));

        List<Line> lines = new ArrayList<>();
        int indent = 17;
        for (var line : c.font().split(s.display().getDescription(), w() - indent)) lines.add(new Line(line, null));
        AdvancementHolder holder = s.node().holder();
        var requirements = holder.value().requirements();
        if (requirements.size() >= 2) {
            AdvancementProgress p = progress().get(holder);
            for (List<String> group : requirements.requirements()) {
                for (String name : group) {
                    CriterionProgress cp = p == null ? null : p.getCriterion(name);
                    Boolean tick = cp != null && cp.isDone();
                    Component text = Component.translatable(CRITERION + holder.id() + "." + name);
                    for (var line : c.font().split(text, w() - indent)) {
                        lines.add(new Line(line, tick));
                        tick = null;
                    }
                }
            }
        }
        y += 31;
        int rows = (bottom - y - 4) / LINE;
        boolean clipped = lines.size() > rows;
        if (clipped) rows--;
        int first = notes.from(lines.size(), rows, left, split, w(), bottom - split);
        LedgerInk.ruled(g, left, y, w(), rows, LINE, indent);
        for (int i = 0; i < rows && first + i < lines.size(); i++) {
            Line line = lines.get(first + i);
            if (line.tick() != null) {
                LedgerInk.outline(g, left + 1, y + 2, 7, 7, FADED);
                if (line.tick()) AdvancementChart.check(g, left + 5, y + 4, RED_INK);
            }
            g.drawString(c.font(), line.words(), left + indent, y + 1, INK, false);
            y += LINE;
        }
        if (clipped) {
            c.right((first + 1) + "–" + (first + rows) + " / " + lines.size(), left + w() - 50, y + 4, BRASS_DARK);
            notes.arrows(g, c.font(), left + w() - 39, y + 4, rows, c.hot());
        }
    }

    /** The furthest act begun, else the first tab: where the page opens. */
    @Nullable
    private static Tab latestAct(List<Tab> tabs) {
        Tab best = null;
        var progress = progress();
        for (Tab t : tabs) if (t.entry().act() != null && done(t.root(), progress)
                && (best == null || t.entry().act() >= best.entry().act())) best = t;
        return best != null || tabs.isEmpty() ? best : tabs.get(0);
    }

    /** Prefer the first ready route marker in Wayfinder order. */
    private static Step suggested(Tab tab, List<Step> steps) {
        var progress = progress();
        Step best = steps.get(0);
        int score = Integer.MAX_VALUE;
        int groupSize = tab.entry().route().size() + Role.values().length;
        for (Step s : steps) {
            if (s.earned()) continue;
            var holder = s.node().holder();
            int rank = tab.entry().route().indexOf(holder.id());
            int priority = rank >= 0 ? rank : tab.entry().route().size() + s.role().ordinal();
            AdvancementProgress p = progress.get(holder);
            if (s.node().parent() != null && !done(s.node().parent(), progress)) priority += groupSize;
            for (List<String> group : holder.value().requirements().requirements()) {
                for (String name : group) {
                    if (!name.startsWith("after")) continue;
                    CriterionProgress cp = p == null ? null : p.getCriterion(name);
                    if (cp == null || !cp.isDone()) priority += groupSize;
                }
            }
            if (priority < score) { best = s; score = priority; }
        }
        return best;
    }

    // ---- What the client holds -----------------------------------------------------------------------------

    private static Map<AdvancementHolder, AdvancementProgress> progress() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return Map.of();
        return ((ClientAdvancementsAccessor) mc.player.connection.getAdvancements()).exile$progress();
    }

    /** The acts and trades begun, in the index's order (any tab the index lacks comes after, as the tree has it). */
    private static List<Tab> tabs() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return List.of();
        ClientAdvancements adv = mc.player.connection.getAdvancements();
        Map<AdvancementHolder, AdvancementProgress> progress = progress();
        List<Tab> out = new ArrayList<>();
        for (ProgressIndex.Root r : ProgressIndex.roots(adv.getTree())) {
            AdvancementNode root = r.node();
            Optional<DisplayInfo> shown = root.holder().value().display();
            if (shown.isEmpty()) continue;
            int[] counts = new int[2];
            count(root, progress, counts);
            if (done(root, progress) || counts[0] > 0) out.add(new Tab(root, r.entry(), shown.get(), counts[0], counts[1]));
        }
        return out;
    }

    /** Count visible descendants for the index. Only the open chapter needs markers and route lookups. */
    private static void count(AdvancementNode parent, Map<AdvancementHolder, AdvancementProgress> progress, int[] counts) {
        for (AdvancementNode child : parent.children()) {
            if (child.holder().value().display().isEmpty()) continue;
            counts[1]++;
            if (done(child, progress)) counts[0]++;
            count(child, progress, counts);
        }
    }

    private static void collect(AdvancementNode node, ProgressIndex.Entry entry,
                                Map<AdvancementHolder, AdvancementProgress> progress, List<Step> steps) {
        Optional<DisplayInfo> d = node.holder().value().display();
        if (d.isEmpty()) return;
        steps.add(new Step(node, d.get(), done(node, progress), entry.role(node)));
        for (AdvancementNode child : node.children()) collect(child, entry, progress, steps);
    }

    private static boolean done(AdvancementNode node, Map<AdvancementHolder, AdvancementProgress> progress) {
        AdvancementProgress p = progress.get(node.holder());
        return p != null && p.isDone();
    }
}

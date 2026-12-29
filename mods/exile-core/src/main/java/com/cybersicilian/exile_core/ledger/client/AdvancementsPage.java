package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;
import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.w;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.BRASS_DARK;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.FADED;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.INK;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.RED_INK;

import com.cybersicilian.exile_core.ledger.client.ProgressIndex.Role;
import com.cybersicilian.exile_core.mixin.ClientAdvancementsAccessor;
import com.cybersicilian.exile_core.ledger.client.AdvancementSearch.Hit;
import java.util.ArrayDeque;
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
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import org.lwjgl.glfw.GLFW;

/** The Diary's field notes and facing chart. Plan ahead uses a separate, public chart. */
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
    final AdvancementSearch search = new AdvancementSearch(this::visit);
    final AdvancementTabs edge = new AdvancementTabs(this::open);
    private final AdvancementKeys keys = new AdvancementKeys();
    private final AdvancementDesk desk = new AdvancementDesk(id -> {
        Hit hit = search.lookup(id);
        if (hit != null) visit(hit);
    });
    private boolean planning;
    private final ArrayDeque<ResourceLocation> trail = new ArrayDeque<>();
    private boolean checklist, missingOnly, returnToIndex;
    private final ListScroll index = new ListScroll(), notes = new ListScroll();
    @Nullable private String openRoot;
    @Nullable private AdvancementNode picked, reading, chapter;
    private boolean focus;
    private int left, top, split, bottom;

    void reload() {
        chapter = null;
        search.reload();
    }

    void resetInput() {
        camera.cancel();
        keys.reset();
        search.focus(false);
    }

    boolean key(int key) {
        if (chapter == null) return false;
        if (key == GLFW.GLFW_KEY_PAGE_DOWN || key == GLFW.GLFW_KEY_PAGE_UP) {
            notes.scrolled(left + 1, split + 1, key == GLFW.GLFW_KEY_PAGE_DOWN ? -1 : 1);
            return true;
        }
        return keys.press(key, search, this::open, s -> {
            Hit h = search.lookup(s.node().holder().id());
            if (h != null) visit(h);
        }, this::locate);
    }

    private void open(Tab tab) {
        openRoot = tab.root().holder().id().toString();
        follow();
    }

    private void plan(boolean ahead) {
        planning = ahead;
        if (search.queued()) search.queue(false);
        returnToIndex = true;
        locate();
    }

    private void visit(Hit hit) {
        if (reading != null && reading != hit.node()) {
            if (trail.size() == 32) trail.removeLast();
            trail.push(reading.holder().id());
        }
        show(hit);
    }

    private void show(Hit hit) {
        planning = AdvancementGuide.get().node(hit.id()) == hit.node();
        chapter = hit.root();
        openRoot = chapter.holder().id().toString();
        picked = hit.node();
        locate();
    }

    static Component criterion(AdvancementHolder holder, String name) {
        return Component.translatableWithFallback(CRITERION + holder.id() + "." + name, name.replace('_', ' '));
    }

    void draw(LedgerCtx c) {
        AdvancementTracker.route();
        List<Tab> tabs = tabs();
        Tab open = tabs.stream().filter(t -> t.root().holder().id().toString().equals(openRoot)).findFirst()
                .orElseGet(() -> latestAct(tabs));
        edge.frame(tabs, open, planning);
        c.header(tr("tab.tree"), c.lx());
        if (open == null) {
            c.wrap(tr("advancements.none"), c.lx(), c.top() + 22, INK);
            camera.cancel();
            chapter = reading = picked = null;
            trail.clear();
            return;
        }
        if (chapter != open.root()) {
            chapter = open.root();
            follow();
        }
        List<Step> steps = new ArrayList<>(open.total() + 1);
        collect(open.root(), open.entry(), progress(), steps);
        Step suggested = plannedStep(open, steps);
        Step selected = picked == null ? suggested
                : steps.stream().filter(s -> s.node() == picked).findFirst().orElse(suggested);
        if (reading != selected.node()) {
            reading = selected.node();
            notes.home();
            // The map's chapter key opens its requirements directly. Ordinary entries start with the field note.
            checklist = reading.parent() == null && !selected.earned();
            missingOnly = false;
            focus = true;
        }
        left = c.lx();
        top = c.top();
        bottom = c.bottom();
        keys.frame(tabs, steps, selected, open);
        int start = desk.tabs(c, search.line(c) + 1, search, planning, this::plan);
        int slots = Math.clamp((bottom - start - 170) / TAB_ROW, 3, 6);
        if (search.active()) returnToIndex = true;
        split = search.active() ? search.results(c, start, slots, reading) : contents(c, tabs, open, start, slots);
        if (keys.list() || search.focused()) LedgerInk.outline(c.g(), left - 4, start - 2, w() + 8, split - start, BRASS_DARK);
        detail(c, selected);
        int foot = camera.overview() ? c.bottom() : recipes.draw(c, selected.node().holder().id());
        foot = desk.unlock(c, open, selected, foot, chart, keys.map());
        chart.draw(c, open, steps, selected, suggested, foot, focus, this::follow, this::locate);
        focus = false;
    }

    private Step plannedStep(Tab open, List<Step> steps) {
        if (planning && !steps.getFirst().earned()) return steps.getFirst();
        var route = AdvancementTracker.route();
        if (!route.isEmpty()) for (Step step : steps)
            if (step.node().holder().id().equals(route.getLast().id())) return step;
        return suggested(open, steps);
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
            Hit found = hit == null ? null : search.lookup(hit.node().holder().id());
            if (found != null) visit(found);
        });
    }

    boolean scroll(double x, double y, double dy) {
        if (chapter == null) return false;
        if (edge.scroll(x, y, dy)) return true;
        if (camera.contains(x, y)) {
            if (dy < 0) camera.overview(true);
            if (dy > 0 && camera.overview()) locate();
            return true;
        }
        if (x < left || x >= left + w() || y < top || y >= bottom) return false;
        if (y >= split) notes.scrolled(x, y, dy);
        else if (search.active()) search.scrolled(x, y, dy);
        else index.scrolled(x, y, dy);
        return true;
    }

    /** Keep room for the entry even after all 32 roots have been found. */
    private int contents(LedgerCtx c, List<Tab> tabs, Tab open, int start, int slots) {
        int rows = Math.min(tabs.size(), slots);
        int end = start + 3 + rows * TAB_ROW;
        if (focus || returnToIndex) index.reveal(tabs.indexOf(open), rows);
        returnToIndex = false;
        int cursor = keys.cursor(index, rows);
        int first = index.from(tabs.size(), rows, left, top, w(), end - top);
        if (tabs.size() > rows) AdvancementSearch.range(c, index, first, rows, tabs.size());
        for (int i = 0; i < rows; i++) {
            Tab t = tabs.get(first + i);
            int y = start + i * TAB_ROW;
            boolean on = t == open;
            if (cursor == first + i) LedgerInk.outline(c.g(), left - 2, y - 1, w() + 4, TAB_ROW + 1, INK);
            if (on) AdvancementChart.ribbon(c.g(), left, y, w(), TAB_ROW - 1);
            LedgerInk.smallItem(c.g(), t.display().getIcon(), left + 5, y + 4);
            Component name = t.display().getTitle();
            c.text(fit(c, name, w() - 118), left + 18, y + 4, on ? LedgerScreen.PAPER : INK);
            int right = left + w() - 10;
            if (planning && !AdvancementGuide.get().done(t.root().holder().id())) {
                c.right(tr("advancements.locked").getString(), right, y + 4, on ? LedgerScreen.PAPER : BRASS_DARK);
            } else if (t.total() > 0) {
                LedgerInk.bar(c.g(), right - 84, y + 5, 40, 6, t.earned() / (float) t.total(), on ? INK : RED_INK);
                c.right(t.earned() + "/" + t.total(), right, y + 4, on ? LedgerScreen.PAPER : BRASS_DARK);
            }
            c.hot().add(left, y, w(), TAB_ROW, () -> open(t), List.of(name, t.display().getDescription()));
        }
        return end;
    }

    static Component fit(LedgerCtx c, Component text, int space) {
        String words = text.getString();
        return Component.literal(c.font().width(words) <= space ? words
                : c.font().plainSubstrByWidth(words, space - c.font().width("…")) + "…");
    }

    private record Line(FormattedCharSequence words, @Nullable Boolean tick, @Nullable Hit link) {}

    private void back(LedgerCtx c, int y) {
        while (!trail.isEmpty()) {
            Hit previous = search.lookup(trail.peek());
            if (previous == null || previous.node() == reading) { trail.pop(); continue; }
            int right = left + w();
            c.text(Component.literal("←"), right - 13, y, RED_INK);
            c.hot().add(right - 17, y - 2, 17, 13, () -> {
                if (!trail.isEmpty()) trail.pop();
                show(previous);
            }, List.of(tr("advancements.back"), previous.display().getTitle()));
            return;
        }
    }

    private void detail(LedgerCtx c, Step s) {
        int y = split + 4;
        var g = c.g();
        g.blitSprite(LedgerScreen.sprite("flourish"), left, y, w(), 5);
        y += 10;
        AdvancementChart.seal(g, left + 13, y + 11, s.earned());
        g.renderItem(s.display().getIcon(), left + 5, y + 3);
        back(c, y);
        c.text(fit(c, s.display().getTitle(), w() - 54), left + 33, y, INK);
        c.hot().add(left, y - 2, w() - 18, 13, this::locate, List.of(s.display().getTitle(),
                AdvancementChart.label(s.role()).copy().append(" · ").append(s.state()), tr("advancements.return")));

        List<Line> lines = new ArrayList<>();
        int indent = 17;
        AdvancementHolder holder = s.node().holder();
        var requirements = holder.value().requirements();
        var guide = AdvancementGuide.get();
        List<ResourceLocation> gate = s.node().parent() == null ? guide.links(holder.id(), "c0") : List.of();
        var path = AdvancementTracker.route();
        boolean routed = path.size() > 1 && holder.id().equals(path.getFirst().id());
        boolean showGroups = requirements.size() >= 2 || (s.node().parent() == null && !s.earned());
        boolean details = !gate.isEmpty() || showGroups || routed;
        if (!details || !checklist) {
            for (var line : c.font().split(s.display().getDescription(), w() - indent)) lines.add(new Line(line, null, null));
        }
        if (details) {
            Component toggle = checklist ? Component.literal("◀ ").append(tr("advancements.notes"))
                    : tr("advancements.checklist").copy().append(" ▶");
            c.text(fit(c, toggle, w() - 155), left + 33, y + 14, RED_INK);
            c.hot().add(left + 30, y + 11, w() - 151, 15, () -> {
                checklist = !checklist;
                notes.home();
            }, List.of(toggle));
        } else {
            AdvancementChart.badge(g, s.role(), left + 37, y + 17);
            c.text(s.state(), left + 45, y + 13, BRASS_DARK);
        }
        if (checklist && routed) {
            lines.add(new Line(tr("advancements.route").getVisualOrderText(), null, null));
            for (int i = path.size() - 1; i >= 1; i--) {
                Hit via = search.lookup(path.get(i).id());
                if (via == null) continue;
                var label = Component.literal((path.size() - i) + ". ").append(via.display().getTitle());
                lines.add(new Line(fit(c, label, w() - indent - 14).getVisualOrderText(), null, via));
            }
        }
        if (!gate.isEmpty()) {
            int count = 0;
            for (var id : gate) {
                boolean met = guide.done(id);
                if (met) count++;
                if (!checklist || (missingOnly && met && !s.earned())) continue;
                Hit target = search.lookup(id);
                if (target != null) lines.add(new Line(fit(c, target.display().getTitle(), w() - indent - 14)
                        .getVisualOrderText(), met, target));
            }
            requirementCount(c, s, y, count, gate.size());
        } else if (showGroups) {
            AdvancementProgress p = progress().get(holder);
            int earned = 0;
            for (List<String> group : requirements.requirements()) {
                boolean met = false;
                for (String name : group) {
                    CriterionProgress cp = p == null ? null : p.getCriterion(name);
                    if (cp != null && cp.isDone()) met = true;
                }
                if (met) earned++;
                if (!checklist || (missingOnly && met && !s.earned())) continue;
                for (String name : group) {
                    CriterionProgress cp = p == null ? null : p.getCriterion(name);
                    Boolean tick = cp != null && cp.isDone();
                    List<Hit> targets = guide.links(holder.id(), name).stream().map(search::lookup)
                            .filter(java.util.Objects::nonNull).toList();
                    Hit link = targets.size() == 1 ? targets.getFirst() : null;
                    Component words = criterion(holder, name);
                    if (group.size() > 1) words = tr("advancements.option", words);
                    for (var line : c.font().split(words, w() - indent - (link == null ? 0 : 14))) {
                        lines.add(new Line(line, tick, link));
                        tick = null;
                    }
                    if (targets.size() > 1) for (Hit target : targets) {
                        Component title = fit(c, target.display().getTitle(), w() - indent - 23);
                        lines.add(new Line(title.getVisualOrderText(), target.earned(), target));
                    }
                }
            }
            requirementCount(c, s, y, earned, requirements.size());
        }
        int foot = desk.actions(c, s, bottom - 13) ? bottom - 21 : bottom;
        y += 34;
        int rows = (foot - y - 4) / LINE;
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
            Hit target = line.link();
            if (target != null) {
                c.right("→", left + w() - 2, y + 1, RED_INK);
                c.hot().add(left, y, w(), LINE, () -> visit(target), List.of(target.display().getTitle(),
                        target.chapter(), target.display().getDescription()));
            }
            g.drawString(c.font(), line.words(), left + indent, y + 1, target == null ? INK : RED_INK, false);
            y += LINE;
        }
        if (clipped) {
            c.right((first + 1) + "–" + (first + rows) + " / " + lines.size(), left + w() - 50, y + 4, BRASS_DARK);
            notes.arrows(g, c.font(), left + w() - 39, y + 4, rows, c.hot());
        }
    }

    private void requirementCount(LedgerCtx c, Step s, int y, int earned, int total) {
        String count = earned + "/" + total;
        int right = left + w();
        LedgerInk.bar(c.g(), right - 111, y + 15, 54, 5, earned / (float) Math.max(1, total), RED_INK);
        if (checklist && earned > 0 && !s.earned()) {
            c.right((missingOnly ? "− " : "+ ") + count, right, y + 13, RED_INK);
            c.hot().add(right - 51, y + 11, 51, 15, () -> {
                missingOnly = !missingOnly;
                notes.home();
            }, List.of(tr(missingOnly ? "advancements.all" : "advancements.missing")));
        } else c.right(count, right, y + 13, BRASS_DARK);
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

    static Map<AdvancementHolder, AdvancementProgress> progress() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return Map.of();
        return ((ClientAdvancementsAccessor) mc.player.connection.getAdvancements()).exile$progress();
    }

    /** The acts and trades begun, in the index's order (any tab the index lacks comes after, as the tree has it). */
    private List<Tab> tabs() {
        search.begin();
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) { search.finish(); return List.of(); }
        ClientAdvancements adv = mc.player.connection.getAdvancements();
        Map<AdvancementHolder, AdvancementProgress> progress = progress();
        List<Tab> out = new ArrayList<>();
        if (planning && AdvancementGuide.get().roots().isEmpty()) planning = false;
        var roots = planning ? AdvancementGuide.get().roots() : ProgressIndex.roots(adv.getTree());
        for (ProgressIndex.Root r : roots) {
            AdvancementNode root = r.node();
            Optional<DisplayInfo> shown = root.holder().value().display();
            if (shown.isEmpty() || (!planning && !begun(root, progress))) continue;
            int[] counts = new int[2];
            count(root, progress, counts, r);
            out.add(new Tab(root, r.entry(), shown.get(), counts[0], counts[1]));
        }
        search.finish();
        return out;
    }

    private static boolean begun(AdvancementNode node, Map<AdvancementHolder, AdvancementProgress> progress) {
        if (done(node, progress)) return true;
        for (AdvancementNode child : node.children())
            if (child.holder().value().display().isPresent() && begun(child, progress)) return true;
        return false;
    }

    private void count(AdvancementNode node, Map<AdvancementHolder, AdvancementProgress> progress, int[] counts,
                       ProgressIndex.Root root) {
        boolean earned = done(node, progress);
        search.record(root, node, earned);
        if (node != root.node()) {
            counts[1]++;
            if (earned) counts[0]++;
        }
        for (AdvancementNode child : node.children())
            if (child.holder().value().display().isPresent()) count(child, progress, counts, root);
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

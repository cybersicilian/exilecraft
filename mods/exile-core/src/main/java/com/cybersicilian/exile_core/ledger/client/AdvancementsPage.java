package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;
import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.w;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.FADED;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.GOLD;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.INK;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.pageW;

import com.cybersicilian.exile_core.mixin.ClientAdvancementsAccessor;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementNode;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.advancements.AdvancementType;
import net.minecraft.advancements.CriterionProgress;
import net.minecraft.advancements.DisplayInfo;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientAdvancements;
import net.minecraft.network.chat.Component;

/**
 * The Advancements page (Diary chapter): the whole progression tree, written into the book (Ian, 2026-12-12: "the
 * advancement view should be reconfigured to be in the journal completely"; docs/progression/advancements.md). There is
 * no other tree screen: the advancements key and the pause menu's button open this page ({@link LedgerClient}).
 *
 * <p>On the left, every act and trade begun, in the order {@link ProgressIndex} gives, with how much of each is earned;
 * under them the step picked: its title, what it says to do, and (for a step of two or more requirements) its
 * requirements as a checklist, ticked in ink when done. On the right, the open tab drawn as a tree in ink on the page,
 * laid out as the game lays it out: earned steps in colour in a ruled frame, the ones still to do as pencil shapes,
 * challenges framed in gold. Every step the client was sent shows (the game already keeps back hidden ones and those
 * too far ahead). Drag the tree to move it about the page; click a step to read it on the left. Reads only what the
 * client was sent, so it needs nothing from the server.
 */
final class AdvancementsPage {
    private static final int TAB_ROW = 10, ROW = 10;
    /** A step's frame, and the room one step of the game's layout takes across and down the page. */
    private static final int FRAME = 20, CELL_X = 26, CELL_Y = 24;
    /** Each criterion's line, written by tools/advancements/gen.py (the key prefix is the one the old tree screen read). */
    private static final String CRITERION = "betteradvancements.criterion.";

    /** One step as the page shows it. */
    private record Step(AdvancementNode node, DisplayInfo display, boolean earned) {}

    /** A tab begun, with its steps (root first) and how many are earned of how many it has. */
    private record Tab(AdvancementNode root, @Nullable Integer act, DisplayInfo display, List<Step> steps, int earned, int total) {}

    @Nullable private String openRoot;
    @Nullable private AdvancementNode picked;
    /** How far the tree has been dragged from where it first sits; and the area it was last drawn in, for the drag. */
    private float panX, panY;
    private int areaX0, areaY0, areaX1, areaY1;

    void draw(LedgerCtx c) {
        List<Tab> tabs = tabs();
        Tab open = tabs.stream().filter(t -> t.root().holder().id().toString().equals(openRoot)).findFirst()
                .orElse(latestAct(tabs));
        int x = c.lx(), y = c.top();
        c.header(tr("tab.tree"), x);
        y += 18;
        if (tabs.isEmpty()) c.wrap(tr("advancements.none"), x, y, FADED);
        for (Tab t : tabs) {
            if (y + TAB_ROW > c.bottom() - 70) break;
            boolean on = t == open;
            c.text(t.display().getTitle(), x, y, on ? GOLD : INK);
            c.right(t.earned() + "/" + t.total(), x + w(), y, FADED);
            String id = t.root().holder().id().toString();
            c.hot().add(x, y - 1, w(), TAB_ROW, () -> { openRoot = id; picked = null; panX = panY = 0; },
                    List.of(t.display().getTitle(), t.display().getDescription()));
            y += TAB_ROW;
        }
        if (open == null) return;
        detail(c, open, y + 6);
        tree(c, open);
    }

    /** Drags the tree about its page; whether the drag was on it. */
    boolean dragged(double mouseX, double mouseY, double dx, double dy) {
        if (mouseX < areaX0 || mouseX >= areaX1 || mouseY < areaY0 || mouseY >= areaY1) return false;
        panX += (float) dx;
        panY += (float) dy;
        return true;
    }

    /** The furthest act begun, else the first tab: where the page opens. */
    @Nullable
    private static Tab latestAct(List<Tab> tabs) {
        Tab best = tabs.isEmpty() ? null : tabs.get(0);
        for (Tab t : tabs) if (t.act() != null && (best.act() == null || t.act() >= best.act())) best = t;
        return best;
    }

    // ---- The step picked -----------------------------------------------------------------------------------

    /** The step picked (else the first still to do, else the root), under the tabs. */
    private void detail(LedgerCtx c, Tab open, int y) {
        Step s = open.steps().stream().filter(st -> st.node() == picked).findFirst()
                .orElse(open.steps().stream().filter(st -> !st.earned()).findFirst().orElse(open.steps().get(0)));
        int x = c.lx();
        LedgerInk.smallItem(c.g(), s.display().getIcon(), x, y);
        c.text(s.display().getTitle(), x + 11, y, colour(s));
        y = c.wrap(s.display().getDescription(), x, y + ROW + 2, s.earned() ? INK : FADED);
        AdvancementHolder holder = s.node().holder();
        if (holder.value().requirements().size() < 2) return;
        AdvancementProgress p = progress().get(holder);
        y += 4;
        for (List<String> group : holder.value().requirements().requirements()) {
            for (String name : group) {
                if (y + ROW > c.bottom()) return;
                CriterionProgress cp = p == null ? null : p.getCriterion(name);
                boolean done = cp != null && cp.isDone();
                tick(c.g(), x, y + 1, done);
                c.text(Component.translatable(CRITERION + holder.id() + "." + name), x + 9, y, done ? INK : FADED);
                y += ROW;
            }
        }
    }

    /** A small ruled box, inked in when done. */
    private static void tick(GuiGraphics g, int x, int y, boolean done) {
        LedgerInk.outline(g, x, y, 6, 6, done ? INK : FADED);
        if (done) g.fill(x + 2, y + 2, x + 4, y + 4, INK);
    }

    // ---- The tree ------------------------------------------------------------------------------------------

    /** The open tab drawn as a tree on the right page, centred where it fits and dragged about where it doesn't. */
    private void tree(LedgerCtx c, Tab open) {
        int x0 = c.rx(), x1 = c.rx() + pageW() - 6;
        c.header(open.display().getTitle(), x0);
        int y0 = c.top() + 16, y1 = c.bottom();
        areaX0 = x0; areaY0 = y0; areaX1 = x1; areaY1 = y1;
        float minX = Float.MAX_VALUE, minY = Float.MAX_VALUE, maxX = -Float.MAX_VALUE, maxY = -Float.MAX_VALUE;
        for (Step s : open.steps()) {
            minX = Math.min(minX, s.display().getX()); maxX = Math.max(maxX, s.display().getX());
            minY = Math.min(minY, s.display().getY()); maxY = Math.max(maxY, s.display().getY());
        }
        int treeW = Math.round((maxX - minX) * CELL_X) + FRAME, treeH = Math.round((maxY - minY) * CELL_Y) + FRAME;
        int roomW = x1 - x0, roomH = y1 - y0;
        // Where it fits, it sits in the middle and stays; where it doesn't, it starts at the root's corner and drags.
        panX = treeW <= roomW ? 0 : Math.max(roomW - treeW - 4, Math.min(4, panX));
        panY = treeH <= roomH ? 0 : Math.max(roomH - treeH - 4, Math.min(4, panY));
        int ox = x0 + (treeW <= roomW ? (roomW - treeW) / 2 : Math.round(panX)) - Math.round(minX * CELL_X);
        int oy = y0 + (treeH <= roomH ? (roomH - treeH) / 2 : Math.round(panY)) - Math.round(minY * CELL_Y);
        Box area = new Box(x0, y0, x1, y1);
        Map<AdvancementNode, Step> shown = new java.util.HashMap<>();
        for (Step s : open.steps()) shown.put(s.node(), s);
        for (Step s : open.steps()) {   // the lines first, under the frames, as the game draws them: out, down, across
            AdvancementNode parent = s.node().parent();
            Step from = parent == null ? null : shown.get(parent);
            if (from == null) continue;
            int px = ox + Math.round(from.display().getX() * CELL_X) + FRAME, py = oy + Math.round(from.display().getY() * CELL_Y) + FRAME / 2;
            int cx = ox + Math.round(s.display().getX() * CELL_X), cy = oy + Math.round(s.display().getY() * CELL_Y) + FRAME / 2;
            int mid = (px + cx) / 2, colour = s.earned() ? INK : FADED;
            area.hLine(c.g(), px, mid, py, colour);
            area.vLine(c.g(), mid, py, cy, colour);
            area.hLine(c.g(), mid, cx, cy, colour);
        }
        for (Step s : open.steps()) {
            int x = ox + Math.round(s.display().getX() * CELL_X), y = oy + Math.round(s.display().getY() * CELL_Y);
            if (!area.holds(x, y, FRAME, FRAME)) continue;
            frame(c.g(), s, x, y, s.node() == picked);
            if (s.earned()) c.g().renderItem(s.display().getIcon(), x + 2, y + 2);
            else LedgerInk.silhouette(c.g(), s.display().getIcon(), x + 2, y + 2);
            AdvancementNode node = s.node();
            c.hot().add(x, y, FRAME, FRAME, () -> picked = node, List.of(s.display().getTitle(), s.display().getDescription()));
        }
    }

    /** A step's frame: ruled for a task, cut-cornered for a goal, doubled in gold for a challenge; washed once earned. */
    private static void frame(GuiGraphics g, Step s, int x, int y, boolean on) {
        AdvancementType type = s.display().getType();
        int line = type == AdvancementType.CHALLENGE ? GOLD : s.earned() ? INK : FADED;
        if (s.earned()) g.fill(x + 1, y + 1, x + FRAME - 1, y + FRAME - 1, 0x223A2A1A);
        if (on) g.fill(x + 1, y + 1, x + FRAME - 1, y + FRAME - 1, 0x33A8781A);
        if (type == AdvancementType.GOAL) {
            g.fill(x + 2, y, x + FRAME - 2, y + 1, line);
            g.fill(x + 2, y + FRAME - 1, x + FRAME - 2, y + FRAME, line);
            g.fill(x, y + 2, x + 1, y + FRAME - 2, line);
            g.fill(x + FRAME - 1, y + 2, x + FRAME, y + FRAME - 2, line);
            g.fill(x + 1, y + 1, x + 2, y + 2, line);
            g.fill(x + FRAME - 2, y + 1, x + FRAME - 1, y + 2, line);
            g.fill(x + 1, y + FRAME - 2, x + 2, y + FRAME - 1, line);
            g.fill(x + FRAME - 2, y + FRAME - 2, x + FRAME - 1, y + FRAME - 1, line);
        } else {
            LedgerInk.outline(g, x, y, FRAME, FRAME, line);
            if (type == AdvancementType.CHALLENGE) LedgerInk.outline(g, x - 2, y - 2, FRAME + 4, FRAME + 4, line);
        }
    }

    /** The tree's room on the page: lines are cut at its edges, and a frame shows only whole inside it. */
    private record Box(int x0, int y0, int x1, int y1) {
        boolean holds(int x, int y, int w, int h) { return x >= x0 && y >= y0 && x + w <= x1 && y + h <= y1; }

        void hLine(GuiGraphics g, int a, int b, int y, int colour) {
            if (y < y0 || y >= y1) return;
            int from = Math.max(x0, Math.min(a, b)), to = Math.min(x1, Math.max(a, b) + 1);
            if (from < to) g.fill(from, y, to, y + 1, colour);
        }

        void vLine(GuiGraphics g, int x, int a, int b, int colour) {
            if (x < x0 || x >= x1) return;
            int from = Math.max(y0, Math.min(a, b)), to = Math.min(y1, Math.max(a, b) + 1);
            if (from < to) g.fill(x, from, x + 1, to, colour);
        }
    }

    private static int colour(Step s) {
        if (!s.earned()) return FADED;
        return s.display().getType() == AdvancementType.CHALLENGE ? GOLD : INK;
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
            List<Step> steps = new ArrayList<>();
            steps.add(new Step(root, shown.get(), done(root, progress)));
            int[] counts = new int[2];
            walk(root, progress, steps, counts);
            if (done(root, progress) || counts[0] > 0) out.add(new Tab(root, r.act(), shown.get(), steps, counts[0], counts[1]));
        }
        return out;
    }

    /** Depth first, in tree order: every step the client holds counts and shows (the server already kept back the rest). */
    private static void walk(AdvancementNode parent, Map<AdvancementHolder, AdvancementProgress> progress, List<Step> out, int[] counts) {
        for (AdvancementNode child : parent.children()) {
            Optional<DisplayInfo> d = child.holder().value().display();
            if (d.isEmpty()) continue;
            boolean earned = done(child, progress);
            counts[1]++;
            if (earned) counts[0]++;
            out.add(new Step(child, d.get(), earned));
            walk(child, progress, out, counts);
        }
    }

    private static boolean done(AdvancementNode node, Map<AdvancementHolder, AdvancementProgress> progress) {
        AdvancementProgress p = progress.get(node.holder());
        return p != null && p.isDone();
    }
}

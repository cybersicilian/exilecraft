package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;
import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.w;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.FADED;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.GOLD;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.INK;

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
import net.minecraft.advancements.DisplayInfo;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientAdvancements;
import net.minecraft.network.chat.Component;

/**
 * The Advancements page (Diary chapter): the progression tree written into the book (docs/progression/advancements.md).
 * On the left, every act and trade begun, in the order {@link ProgressIndex} gives, with how much of each is earned, and
 * under them the step picked, its title and what it says to do. On the right, the open tab's steps in tree order: the
 * earned ones in ink, and the next ones (whose parent is earned, never a hidden one) in pencil. A link at the foot opens
 * the whole tree. Reads the progress the client was sent, so it needs nothing from the server.
 */
final class AdvancementsPage {
    private static final int ROW = 11, TAB_ROW = 10;

    /** One step as the page shows it. */
    private record Step(AdvancementNode node, DisplayInfo display, boolean earned) {}

    /** A tab begun, with its steps shown and how many are earned of how many it has. */
    private record Tab(AdvancementNode root, @Nullable Integer act, DisplayInfo display, List<Step> steps, int earned, int total) {}

    private final ListScroll scroll = new ListScroll();
    @Nullable private String openRoot;
    @Nullable private AdvancementNode picked;

    void draw(LedgerCtx c, Runnable openTree) {
        List<Tab> tabs = tabs();
        Tab open = tabs.stream().filter(t -> t.root().holder().id().toString().equals(openRoot)).findFirst()
                .orElse(latestAct(tabs));
        int x = c.lx(), y = c.top();
        c.header(tr("tab.tree"), x);
        y += 18;
        if (tabs.isEmpty()) c.wrap(tr("advancements.none"), x, y, FADED);
        for (Tab t : tabs) {
            if (y + TAB_ROW > c.bottom() - 60) break;
            boolean on = t == open;
            c.text(t.display().getTitle(), x, y, on ? GOLD : INK);
            c.right(t.earned() + "/" + t.total(), x + w(), y, FADED);
            String id = t.root().holder().id().toString();
            c.hot().add(x, y - 1, w(), TAB_ROW, () -> { openRoot = id; picked = null; scroll.home(); },
                    List.of(t.display().getTitle(), t.display().getDescription()));
            y += TAB_ROW;
        }
        detail(c, open, y + 6);
        Component link = tr("advancements.tree", Minecraft.getInstance().options.keyAdvancements.getTranslatedKeyMessage());
        c.text(link, x, c.bottom() - 10, FADED);
        c.hot().add(x, c.bottom() - 11, w(), 10, openTree, null);
        if (open != null) steps(c, open);
    }

    /** The furthest act begun, else the first tab: where the page opens. */
    @Nullable
    private static Tab latestAct(List<Tab> tabs) {
        Tab best = tabs.isEmpty() ? null : tabs.get(0);
        for (Tab t : tabs) if (t.act() != null && (best.act() == null || t.act() >= best.act())) best = t;
        return best;
    }

    /** The step picked (else the first next one), under the tabs. */
    private void detail(LedgerCtx c, @Nullable Tab open, int y) {
        if (open == null) return;
        Step s = open.steps().stream().filter(st -> st.node() == picked).findFirst()
                .orElse(open.steps().stream().filter(st -> !st.earned()).findFirst().orElse(null));
        if (s == null) return;
        int x = c.lx();
        LedgerInk.smallItem(c.g(), s.display().getIcon(), x, y);
        c.text(s.display().getTitle(), x + 11, y, colour(s));
        c.wrap(s.display().getDescription(), x, y + ROW, s.earned() ? INK : FADED);
    }

    private void steps(LedgerCtx c, Tab open) {
        int x = c.rx(), top = c.top() + 18;
        c.header(open.display().getTitle(), x);
        int rows = Math.max(1, (c.bottom() - 12 - top) / ROW);
        int from = scroll.from(open.steps().size(), rows, x, top, w(), rows * ROW);
        int y = top;
        for (int i = from; i < open.steps().size() && i < from + rows; i++) {
            Step s = open.steps().get(i);
            LedgerInk.smallItem(c.g(), s.display().getIcon(), x, y);
            c.text(s.display().getTitle(), x + 11, y, colour(s));
            AdvancementNode node = s.node();
            c.hot().add(x, y - 1, w(), ROW, () -> picked = node, List.of(s.display().getTitle(), s.display().getDescription()));
            y += ROW;
        }
        scroll.arrows(c.g(), c.font(), x, c.bottom() - 10, rows, c.hot());
    }

    private static int colour(Step s) {
        if (!s.earned()) return FADED;
        return s.display().getType() == AdvancementType.CHALLENGE ? GOLD : INK;
    }

    /** The acts and trades begun, in the index's order (any tab the index lacks comes after, as the tree has it). */
    private static List<Tab> tabs() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return List.of();
        ClientAdvancements adv = mc.player.connection.getAdvancements();
        Map<AdvancementHolder, AdvancementProgress> progress = ((ClientAdvancementsAccessor) adv).exile$progress();
        List<Tab> out = new ArrayList<>();
        for (ProgressIndex.Root r : ProgressIndex.roots(adv.getTree())) {
            AdvancementNode root = r.node();
            Optional<DisplayInfo> shown = root.holder().value().display();
            if (shown.isEmpty()) continue;
            List<Step> steps = new ArrayList<>();
            int[] counts = new int[2];
            walk(root, progress, steps, counts);
            if (done(root, progress) || counts[0] > 0) out.add(new Tab(root, r.act(), shown.get(), steps, counts[0], counts[1]));
        }
        return out;
    }

    /** Depth first, in tree order: every step counts; an earned one shows, and so does an unhidden one whose parent is earned. */
    private static void walk(AdvancementNode parent, Map<AdvancementHolder, AdvancementProgress> progress, List<Step> out, int[] counts) {
        boolean parentEarned = done(parent, progress);
        for (AdvancementNode child : parent.children()) {
            Optional<DisplayInfo> d = child.holder().value().display();
            if (d.isEmpty()) continue;
            boolean earned = done(child, progress);
            counts[1]++;
            if (earned) counts[0]++;
            if (earned || (parentEarned && !d.get().isHidden())) out.add(new Step(child, d.get(), earned));
            walk(child, progress, out, counts);
        }
    }

    private static boolean done(AdvancementNode node, Map<AdvancementHolder, AdvancementProgress> progress) {
        AdvancementProgress p = progress.get(node.holder());
        return p != null && p.isDone();
    }
}

package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.AdvancementTracker.QUEUE;
import static com.cybersicilian.exile_core.ledger.client.AdvancementsPage.fit;
import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;
import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.w;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.BRASS_DARK;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.INK;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.RED_INK;

import com.cybersicilian.exile_core.ledger.client.AdvancementsPage.Step;
import com.cybersicilian.exile_core.ledger.client.AdvancementsPage.Tab;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** Index tabs, the mark for a planned goal, and the key to the next chapter. */
final class AdvancementDesk {
    private static final int BUTTON_W = 70, BUTTON_H = 18, BUTTON_GAP = 5;
    private final Consumer<ResourceLocation> visit;
    private ResourceLocation next;
    private Set<ResourceLocation> gates = Set.of();

    AdvancementDesk(Consumer<ResourceLocation> visit) { this.visit = visit; }

    private static void link(LedgerCtx c, int x, int y, int width, Component name, boolean on, Runnable click, Component tip) {
        c.text(fit(c, name, width - 3), x, y, on ? RED_INK : INK);
        if (on) c.g().fill(x, y + 9, x + Math.min(width - 3, c.font().width(name)), y + 10, RED_INK);
        c.hot().add(x - 1, y - 2, width, 13, click, List.of(tip));
    }

    int tabs(LedgerCtx c, int y, AdvancementSearch search, boolean planning, Consumer<Boolean> plan) {
        int x = c.lx();
        link(c, x, y, 77, tr("advancements.journal"), !planning && !search.queued(),
                () -> plan.accept(false), tr("advancements.journal_tip"));
        link(c, x + 77, y, 88, tr("advancements.ahead"), planning && !search.queued(),
                () -> plan.accept(true), tr("advancements.ahead_tip"));
        link(c, x + 165, y, w() - 165, tr("advancements.queue", QUEUE.size()), search.queued(),
                () -> search.queue(!search.queued()), tr("advancements.queue_tip"));
        return y + 15;
    }

    private static void button(LedgerCtx c, int x, int y, Component label, boolean pin, boolean pinned,
                               Runnable click, Component tip) {
        int top = y - 5;
        boolean hover = c.mouseX() >= x && c.mouseX() < x + BUTTON_W
                && c.mouseY() >= top && c.mouseY() < top + BUTTON_H;
        LedgerInk.slip(c.g(), x, top, BUTTON_W, BUTTON_H, hover);
        // Leave the lower and right shadow of the paper visible outside the ink.
        LedgerInk.outline(c.g(), x, top, BUTTON_W - 1, BUTTON_H - 1, hover || pinned ? RED_INK : BRASS_DARK);
        int iconWidth = pin ? 13 : 0;
        Component text = fit(c, label, BUTTON_W - iconWidth - 10);
        int start = x + (BUTTON_W - iconWidth - c.font().width(text)) / 2;
        if (pin) c.g().blitSprite(LedgerScreen.sprite(pinned ? "recipe/pin_on" : "recipe/pin"), start, y - 1, 9, 9);
        c.text(text, start + iconWidth, y, pinned || hover ? RED_INK : INK);
        c.hot().add(x, top, BUTTON_W, BUTTON_H, click, List.of(tip));
    }

    boolean actions(LedgerCtx c, Step step, int y) {
        ResourceLocation id = step.node().holder().id();
        if (step.earned() || AdvancementGuide.get().node(id) == null) return false;
        int pos = QUEUE.index(id), x = c.lx() + 12; // clear the page-turn corner
        int second = x + BUTTON_W + BUTTON_GAP;
        boolean pinned = pos == 0;
        button(c, x, y, tr(pinned ? "advancements.pinned" : "advancements.pin"), true, pinned,
                pinned ? () -> QUEUE.remove(id) : () -> QUEUE.pin(id),
                tr(pinned ? "advancements.remove" : "advancements.pin_tip"));
        if (!pinned) {
            boolean queued = pos > 0;
            button(c, second, y, tr(queued ? "advancements.remove" : "advancements.append"), false, false,
                    queued ? () -> QUEUE.remove(id) : () -> QUEUE.add(id),
                    tr(queued ? "advancements.remove" : "advancements.queue_tip"));
        } else {
            var path = AdvancementTracker.route();
            if (path.size() > 1) {
                var action = path.getLast();
                Component title = AdvancementGuide.get().title(action.id());
                link(c, second, y, c.lx() + w() - second, Component.literal("→ ").append(title), false,
                        () -> visit.accept(action.id()), AdvancementTracker.action(action));
            }
        }
        if (pos > 0) c.right(tr("advancements.position", pos + 1).getString(), c.lx() + w(), y, BRASS_DARK);
        return true;
    }

    /** Return the new bottom of the chart. The strip opens the same root whose rules supply the count. */
    int unlock(LedgerCtx c, Tab tab, Step selected, int foot, AdvancementChart chart, boolean keyboard) {
        var guide = AdvancementGuide.get();
        ResourceLocation root = tab.root().holder().id();
        ResourceLocation destination = guide.nextChapter(tab.entry());
        // A trade chapter can open from one step on the act map. Show its key while that step is selected.
        var opens = guide.opens(selected.node().holder().id());
        if (!opens.isEmpty() && (destination == null || !opens.contains(destination))) destination = opens.getFirst();
        if (!java.util.Objects.equals(destination, next)) {
            next = destination;
            gates = next == null ? Set.of() : Set.copyOf(guide.links(next, "c0"));
        }
        chart.keyboard(keyboard);
        ResourceLocation id = destination == null ? root : destination;
        if (guide.node(id) == null) return foot;
        int x = c.rx(), y = foot - 16;
        int earned = 0;
        for (var gate : gates) if (guide.done(gate)) earned++;
        String status = guide.done(id) ? "✔" : gates.isEmpty() ? "" : earned + "/" + gates.size();
        var display = guide.node(id).holder().value().display().orElseThrow();
        Component title = destination == null ? tr("advancements.opens_here", display.getTitle())
                : tr("advancements.unlock", display.getTitle());
        AdvancementChart.key(c.g(), x + 8, y + 5);
        c.text(fit(c, title, w() - 28 - c.font().width(status)), x + 21, y + 1, BRASS_DARK);
        c.right(status, x + w() - 1, y + 1, BRASS_DARK);
        c.hot().add(x, y - 1, w(), 14, () -> visit.accept(id),
                List.of(title, display.getDescription(), tr("advancements.gates")));
        return y - 2;
    }
}

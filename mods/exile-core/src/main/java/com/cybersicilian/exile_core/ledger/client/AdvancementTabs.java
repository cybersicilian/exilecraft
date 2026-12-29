package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.INK;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.RED_INK;

import com.cybersicilian.exile_core.ledger.client.AdvancementsPage.Tab;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** A second fore-edge for advancement chapters. Always reachable alongside search and the queue. */
final class AdvancementTabs {
    private static final int WIDTH = 24, HEIGHT = 24, PITCH = 26, ARROW = 14;
    private final ListScroll scroll = new ListScroll();
    private final Consumer<Tab> open;
    private final AdvancementKeys keys;
    private List<Tab> tabs = List.of();
    private int current = -1, capacity;
    private boolean reveal, planning;
    private int x, top, bottom;

    AdvancementTabs(Consumer<Tab> open, AdvancementKeys keys) {
        this.open = open;
        this.keys = keys;
    }

    void frame(List<Tab> tabs, Tab selected, boolean planning) {
        int index = selected == null ? -1 : tabs.indexOf(selected);
        reveal |= index != current || tabs.size() != this.tabs.size() || planning != this.planning;
        this.tabs = tabs;
        this.planning = planning;
        current = index;
    }

    boolean scroll(double mx, double my, double dy) {
        if (current < 0 || mx < x || mx >= x + WIDTH + 3 || my < top || my >= bottom) return false;
        // Swallow the wheel at either end, including when every chapter fits. Otherwise it turns the book.
        scroll.scrolled(mx, my, dy);
        return true;
    }

    /** Draw after the page scissor lifts. The book reserves 17 pixels of paper and 7 of cover left of the text. */
    void draw(LedgerCtx c) {
        if (current < 0) return;
        x = c.lx() - WIDTH - 4;
        top = c.top();
        int room = c.bottom() - top - 4;
        boolean overflow = tabs.size() * PITCH > room;
        int rows = Math.min(tabs.size(), Math.max(1, (room - (overflow ? 2 * ARROW : 0)) / PITCH));
        bottom = top + rows * PITCH + (overflow ? 2 * ARROW : 0);
        if (reveal || capacity != rows) scroll.reveal(current, rows);
        reveal = false;
        capacity = rows;
        int cursor = keys.cursor(scroll, rows);
        int first = scroll.from(tabs.size(), rows, x, top, WIDTH + 3, bottom - top);
        if (first > 0) arrow(c, top, -rows);
        if (first + rows < tabs.size()) arrow(c, bottom - ARROW, rows);
        int y = top + (overflow ? ARROW : 0);
        for (int i = first; i < first + rows; i++, y += PITCH) {
            tab(c, tabs.get(i), i == current, y);
            if (i == cursor) LedgerInk.outline(c.g(), x - 1, y - 1, WIDTH + 5, HEIGHT + 2, INK);
        }
    }

    private void arrow(LedgerCtx c, int y, int by) {
        boolean up = by < 0;
        LedgerInk.slip(c.g(), x + 3, y, WIDTH - 3, ARROW, false);
        c.text(Component.literal(up ? "▲" : "▼"), x + 10, y + 2, INK);
        c.hot().add(x, y, WIDTH + 3, ARROW, () -> scroll.page(by),
                List.of(tr(up ? "advancements.prev" : "advancements.more")));
    }

    private void tab(LedgerCtx c, Tab tab, boolean active, int y) {
        boolean hover = c.mouseX() >= x && c.mouseX() < x + WIDTH + 3 && c.mouseY() >= y && c.mouseY() < y + HEIGHT;
        boolean locked = planning && !AdvancementGuide.get().done(tab.root().holder().id());
        int left = x + (active ? 0 : hover ? 1 : 3);
        var g = c.g();
        if (active) g.setColor(0.82f, 0.25f, 0.17f, 1f);
        else if (hover) g.setColor(1f, 0.86f, 0.57f, 1f);
        else g.setColor(0.57f, 0.39f, 0.25f, 1f);
        g.blitSprite(LedgerScreen.sprite("tab"), left, y, x + WIDTH - left, HEIGHT);
        g.setColor(1f, 1f, 1f, 1f);
        // A smooth paper inset keeps fine item silhouettes clear of the mottled leather.
        int icon = left + (x + WIDTH - left - 16) / 2;
        g.fill(icon - 1, y + 3, icon + 17, y + 21, INK);
        g.fill(icon, y + 4, icon + 16, y + 20, LedgerScreen.PAPER);
        g.renderItem(tab.display().getIcon(), icon, y + 4);
        if (active) {
            for (int i = 0; i < 4; i++) g.fill(x + WIDTH - 1 + i, y + 8 + i, x + WIDTH + i, y + 16 - i, RED_INK);
        }
        if (locked) lock(g, x + WIDTH - 9, y + 14);
        Component status = locked ? tr("advancements.locked") : Component.literal(tab.earned() + "/" + tab.total());
        c.hot().add(x, y, WIDTH + 3, HEIGHT, () -> open.accept(tab),
                List.of(tab.display().getTitle().copy().append(" · ").append(status), tab.display().getDescription()));
    }

    private static void lock(GuiGraphics g, int x, int y) {
        LedgerInk.outline(g, x + 1, y, 5, 6, INK);
        g.fill(x, y + 3, x + 7, y + 9, INK);
        g.fill(x + 1, y + 4, x + 6, y + 8, LedgerScreen.PAPER);
        g.fill(x + 3, y + 5, x + 4, y + 7, INK);
    }
}

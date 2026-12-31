package com.cybersicilian.exile_legends.realm.client;

import com.cybersicilian.exile_core.ui.client.dusk.CivicGlyph;
import com.cybersicilian.exile_core.ui.client.dusk.DuskTab;
import com.cybersicilian.exile_core.purse.BeadText;
import com.cybersicilian.exile_core.ui.client.dusk.CivicStyle;
import com.cybersicilian.exile_core.ui.client.dusk.DuskArt;
import com.cybersicilian.exile_legends.realm.CouncilNetwork.Book;
import com.cybersicilian.exile_legends.realm.CouncilNetwork.Line;
import com.cybersicilian.exile_legends.realm.CouncilNetwork.Request;
import com.cybersicilian.exile_legends.realm.CouncilNetwork.Tab;
import com.cybersicilian.exile_legends.realm.CouncilNetwork.Turn;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;
import static com.cybersicilian.exile_core.ui.client.dusk.CivicStyle.*;

/** The map stays on the desk. Browsing and reading are local within each window, and only a reviewed line can sign. */
public final class CouncilScreen extends Screen {
    private static final String[] TABS = {"Towns", "Roads", "Titles", "Court", "Offices"};
    private Book book;
    private CouncilLayout layout;
    private final int[] cursors = new int[Tab.values().length];
    private int top, focus, page, pages, pending, flash;
    private String notice;
    private boolean reviewing, reviewShown, uncertain, enterHeld;
    private Request sent;
    private int headline;
    private static CivicGlyph symbol(Tab tab) {
        return switch (tab) {
            case TOWNS -> CivicGlyph.TOWNS;
            case ROADS -> CivicGlyph.ROADS;
            case TITLES -> CivicGlyph.CROWN;
            case COURT -> CivicGlyph.COURT;
            case OFFICES -> CivicGlyph.OFFICES;
        };
    }
    private List<FormattedCharSequence> text = List.of();

    private CouncilScreen(Book opening) {
        super(Component.translatableWithFallback("exile_legends.council.title", "Council Map Folio"));
        receive(opening);
    }

    /** A late server reply must never reopen a closed table or overwrite another screen. */
    public static void show(Book b) {
        Minecraft mc = Minecraft.getInstance();
        if (b.previous() == 0) mc.setScreen(new CouncilScreen(b));
        else if (mc.screen instanceof CouncilScreen s && b.previous() == s.book.token()) {
            s.receive(b);
            s.build();
        }
    }

    private void receive(Book b) {
        if (book == null || b.tab() != book.tab() || b.first() != book.first()) top = 0;
        int selected = b.focus() - b.first();
        if (book != null && book.tab() == b.tab() && sent == Request.REFRESH)
            selected = CouncilSelection.restore(b.lines(), line(), selected);
        book = b;
        layout = null;
        focus = selected;
        cursors[b.tab()] = absolute();
        sent = null;
        uncertain = false;
        page = pending = 0;
        reviewing = false;
        notice = b.notice();
        flash = notice.isEmpty() ? 0 : 110;
    }

    @Override protected void init() {
        layout = measure();
        build();
    }

    private Line line() { return book.lines().get(focus); }
    private int step(CouncilLayout l) { return font.lineHeight + (l.roomy() ? 6 : 1); }
    private int step() { return step(layout); }
    private int lines() { return layout.textRows(reviewing, step(), text.size()); }
    private int absolute() { return book.first() + focus; }
    private boolean actionable() { return !line().verb().isEmpty() && !uncertain && book.token() != 0; }

    private void decision(int direction) {
        int index = CouncilSelection.decision(book.lines(), focus, direction);
        if (index >= 0 && index != focus) choose(book.first() + index);
    }

    private static String heading(Line row) {
        return row.figure().isEmpty() ? row.title() : row.title() + " · " + row.figure();
    }

    private String fit(String s, int w) {
        return font.width(s) <= w ? s : font.plainSubstrByWidth(s, Math.max(0, w - font.width("…"))) + "…";
    }

    private int entryLines(Line r, CouncilLayout l) {
        int room = l.captionWidth();
        if (l.sameLine(font.width(r.title()), font.width(r.figure()))) return 1;
        int names = Math.min(2, font.split(Component.literal(r.title()), room).size());
        return names + (r.figure().isBlank() ? 0 : 1);
    }

    /** Keep rows still while browsing. Only a new server book or a resize needs to measure the window. */
    private CouncilLayout measure() {
        var full = CouncilLayout.fit(width, height);
        int titleLines = 1, depth = 1;
        for (var entry : book.lines()) {
            titleLines = Math.max(titleLines, entryLines(entry, full));
            depth = Math.max(depth, font.split(Component.literal(heading(entry) + "\n" + entry.detail()),
                    full.textWidth(false)).size());
        }
        return full.withLines(titleLines).compact(book.lines().size(), depth * step(full));
    }

    private void build() {
        reviewShown = false;
        setFocused(null);
        clearWidgets();
        if (layout == null) layout = measure();
        var l = layout;
        top = CouncilLayout.reveal(top, focus, l.rows(), book.lines().size());
        String heading = heading(line());
        headline = font.split(Component.literal(heading), l.textWidth(reviewing)).size();
        String body = heading + "\n" + line().detail();
        text = font.split(Component.literal(body), l.textWidth(reviewing));
        pages = Math.max(1, Math.ceilDiv(text.size(), lines()));
        page = Math.clamp(page, 0, pages - 1);
        int box = l.roomy() ? 21 : 16;
        int right = l.right(), startY = l.y() + 5;
        button(right - box, startY, box, box, "×", reviewing ? "Cancel Review" : "Close", false, this::onClose);
        if (book.token() == 0) return;
        if (!reviewing) {
            int refresh = right - box - 3 - (l.roomy() ? 70 : box);
            button(refresh, startY, right - box - 3 - refresh, box, l.roomy() ? "R   Refresh" : "R", "Refresh (R)", false,
                    () -> send(Request.REFRESH, book.tab(), absolute()));
            long available = book.lines().stream().filter(r -> !r.verb().isEmpty()).count();
            if (available > 0 && !uncertain) {
                int span = l.roomy() ? 111 : 40;
                var next = button(refresh - 3 - span, startY, span, box,
                        l.roomy() ? "D   Decisions   " + available : "◆ " + available,
                        "Decisions on this sheet · D for next, Shift + D for previous", false, () -> decision(1));
                next.setTooltip(Tooltip.create(next.getMessage()));
            }
            for (int i = 0; i < TABS.length; i++) {
                int index = i;
                int start = l.tab(i, TABS.length), end = l.tab(i + 1, TABS.length);
                String name = end - start >= 74 ? (i + 1) + "   " + TABS[i] : TABS[i];
                var tab = button(start, l.tabY(), end - start, l.tabHeight(), name, TABS[i] + " (" + (i + 1) + ")",
                        i == book.tab(), () -> tab(index));
                tab.glyph = symbol(Tab.values()[i]);
            }
            for (int i = top; i < Math.min(book.lines().size(), top + l.rows()); i++) {
                var row = book.lines().get(i);
                int index = i;
                Press p = new Press(l.left(), l.body() + (i - top) * l.rowHeight(), l.entryWidth(),
                        l.rowHeight() - 1, row.title(), row.title() + ", " + row.figure() + ". " + row.detail(),
                        i == focus, () -> choose(book.first() + index));
                p.row = row;
                if (entryLines(row, l) > 1) p.titleLines = font.split(Component.literal(row.title()), l.captionWidth());
                p.alternate = (i & 1) != 0;
                if (font.width(heading(row)) > p.getWidth() - 20)
                    p.setTooltip(Tooltip.create(Component.literal(heading(row))));
                addRenderableWidget(p);
            }
            var prev = button(l.left(), l.footer(), l.pager(), l.actionHeight(), l.roomy() ? "‹ Prev" : "‹",
                    "Previous Page", false, () -> move(-l.rows()));
            var next = button(l.split() - 3 - l.pager(), l.footer(), l.pager(), l.actionHeight(), l.roomy() ? "Next ›" : "›",
                    "Next Page", false, () -> move(l.rows()));
            prev.active = absolute() > 0;
            next.active = absolute() + 1 < book.count();
            if (uncertain) button(l.detailX(false), l.footer(), l.detailWidth(false), l.actionHeight(), "Refresh to Verify",
                    "Check the latest ruling before signing", true, () -> send(Request.REFRESH, book.tab(), absolute()));
            else if (actionable()) button(l.detailX(false), l.footer(), l.detailWidth(false), l.actionHeight(),
                    "Review " + line().verb(), "Review " + line().verb(), true, this::review);
        } else {
            Press back = button(l.left(), l.footer(), l.entryWidth(), l.actionHeight(), "Cancel", "Cancel", false, this::onClose);
            setFocused(back);
            boolean more = page + 1 < pages;
            button(l.split() + 3, l.footer(), l.detailWidth(false), l.actionHeight(), more ? "Read On" : "Confirm " + line().verb(),
                    more ? "Read On" : "Confirm " + line().verb() + ". " + body, true,
                    () -> {
                        if (!reviewShown) return;
                        if (more) turnPage(1);
                        else send(Request.COMMIT, book.tab(), absolute());
                    });
        }
        if (pages > 1) {
            int x = l.detailX(reviewing);
            button(x + 3, l.footer() - 20, 20, 15, "‹", "Previous Detail", false, () -> turnPage(-1)).active = page > 0;
            button(l.right() - 23, l.footer() - 20, 20, 15, "›", "Next Detail", false, () -> turnPage(1)).active = page + 1 < pages;
        }
    }

    private Press button(int x, int y, int w, int h, String label, String name, boolean selected, Runnable action) {
        Press b = new Press(x, y, w, h, label, name, selected, action);
        if (name.endsWith(")") || label.length() == 1 || font.width(label) > w - 7) b.setTooltip(Tooltip.create(Component.literal(name)));
        return addRenderableWidget(b);
    }

    private final class Press extends AbstractButton {
        private final String label;
        private final boolean selected;
        private final Runnable action;
        private Line row;
        private List<FormattedCharSequence> titleLines = List.of();
        private CivicGlyph glyph;
        private boolean alternate;

        Press(int x, int y, int w, int h, String label, String name, boolean selected, Runnable action) {
            super(x, y, w, h, Component.literal(BeadText.readable(name)));
            this.label = label;
            this.selected = selected;
            this.action = action;
        }
        @Override public void onPress() { if (pending == 0 || label.equals("×")) action.run(); }
        @Override protected void updateWidgetNarration(NarrationElementOutput out) { defaultButtonNarrationText(out); }
        @Override protected void renderWidget(GuiGraphics g, int mx, int my, float partial) {
            int x = getX(), y = getY(), w = getWidth(), h = getHeight(), cy = y + h / 2;
            boolean lit = isHoveredOrFocused() && active;
            if (glyph != null) {
                DuskTab.draw(g, font, x, y, w, h, glyph, label, label, selected, lit);
                if (isFocused()) DuskArt.box(g, x, y, w - 1, h, ACCENT);
                return;
            }
            if (reviewing && selected && pending == 0) reviewShown = true;
            boolean primary = selected && row == null;
            boolean enabled = active && (pending == 0 || label.equals("×"));
            int ink = !enabled ? SECONDARY : primary ? BASE : selected || lit ? ACCENT : TEXT;
            int bg = primary && enabled ? (lit ? 0xFFFFE0AB : ACCENT)
                    : selected ? FOCUS : lit ? DIVIDER : row == null || alternate ? ROW : SURFACE;
            g.fill(x, y, x + w, y + h, bg);
            if (lit) DuskArt.box(g, x, y, w, h, primary ? BASE : ACCENT);
            if (primary && isFocused()) DuskArt.box(g, x + 2, y + 2, w - 4, h - 4, BASE);
            if (row == null) {
                String shown = fit(label, w - 6);
                g.drawString(font, shown, x + (w - font.width(shown)) / 2, cy - 4, ink, false);
                return;
            }
            if (selected) g.fill(x, y, x + 2, y + h, ACCENT);
            if (!row.verb().isEmpty()) DuskArt.diamond(g, x + layout.markerWidth() / 2, cy, 2, ACCENT);
            int inset = layout.markerWidth();
            if (titleLines.isEmpty()) {
                g.drawString(font, row.title(), x + inset, cy - 4, ink, false);
                g.drawString(font, row.figure(), x + w - 5 - font.width(row.figure()), cy - 4, LINK, false);
            } else {
                int names = Math.min(2, titleLines.size());
                int lines = names + (row.figure().isBlank() ? 0 : 1);
                int textY = y + (h - lines * 10) / 2 + 1;
                for (int i = 0; i < names; i++) {
                    g.drawString(font, titleLines.get(i), x + inset, textY + i * 10, ink, false);
                }
                if (!row.figure().isBlank()) g.drawString(font, fit(row.figure(), layout.captionWidth()),
                        x + inset, textY + names * 10, LINK, false);
            }
        }
    }

    @Override public void renderBackground(GuiGraphics g, int mx, int my, float partial) {
        var l = layout;
        g.fill(0, 0, width, height, 0x9B101415);
        g.fill(l.x(), l.y(), l.x() + l.width(), l.y() + l.height(), BASE);
        DuskArt.box(g, l.x(), l.y(), l.width(), l.height(), DIVIDER);
        g.fill(l.x(), l.tabY() - 2, l.x() + l.width(), l.tabY() - 1, ACCENT);
        String title = pending > 0 ? "Waiting for the Council" : reviewing ? "Review · " + line().verb()
                : flash > 0 ? notice : book.banner();
        var glyph = pending > 0 ? CivicGlyph.CLOCK : reviewing ? CivicGlyph.OFFICES : symbol(Tab.values()[book.tab()]);
        int head = l.y() + (l.roomy() ? 15 : 12);
        glyph.draw(g, l.left() + 2, head - 6);
        int reserved = reviewing ? 45 : l.roomy() ? 233 : 101;
        int titleHeight = l.roomy() ? 14 : 9;
        CivicStyle.heading(g, font, title, l.left() + 18, head - titleHeight / 2, l.inner() - reserved, titleHeight, ACCENT);
        if (!reviewing) {
            int actionY = l.footer() + l.actionHeight() / 2 - 4;
            g.drawCenteredString(font, (absolute() + 1) + " / " + book.count(),
                    (l.left() + l.split()) / 2, actionY, SECONDARY);
            if (!actionable() && !uncertain) g.drawCenteredString(font, "Read Only",
                    (l.split() + l.right()) / 2, actionY, SECONDARY);
        }
        int x = l.detailX(reviewing), y = l.detailY(reviewing);
        g.fill(x, y, l.right(), l.footer() - 3, SURFACE);
        g.fill(x, y, x + 1, l.footer() - 3, DIVIDER);
        for (int i = 0; i < lines() && page * lines() + i < text.size(); i++) {
            int at = page * lines() + i;
            int left = x + l.detailPad(), top = y + l.detailPad() - 1 + i * step();
            if (at == 0 && headline == 1 && l.roomy()) {
                CivicStyle.heading(g, font, heading(line()), left, top, l.textWidth(reviewing), 14, ACCENT);
            } else g.drawString(font, text.get(at), left, top, at < headline ? ACCENT : TEXT, false);
        }
        if (pages > 1) g.drawCenteredString(font, (page + 1) + " / " + pages, (x + l.right()) / 2,
                l.footer() - 17, SECONDARY);
    }

    @Override public Component getNarrationMessage() {
        return Component.literal(BeadText.readable((reviewing ? "Review " + line().verb() : book.banner() + ". " + TABS[book.tab()])
                + ". " + notice + ". " + line().title() + ". " + line().figure() + ". " + line().detail()));
    }

    private void send(Request r, int tab, int index) {
        if (book.token() == 0 || pending != 0 && r != Request.CLOSE) return;
        if (r == Request.COMMIT && !CouncilSelection.canSign(reviewing && reviewShown, pending != 0, uncertain, actionable(), page, pages)) return;
        sent = r;
        PacketDistributor.sendToServer(new Turn(book.token(), r.ordinal(), tab, index));
        pending = 1;
    }

    private void tab(int index) {
        if (index != book.tab()) send(Request.BROWSE, index, cursors[index]);
    }

    private void move(int delta) { choose(Math.clamp(absolute() + delta, 0, book.count() - 1)); }
    private void choose(int index) {
        int local = index - book.first();
        if (local < 0 || local >= book.lines().size()) {
            send(Request.BROWSE, book.tab(), index);
        } else {
            focus = local;
            cursors[book.tab()] = index;
            page = 0;
            build();
        }
    }
    private void review() {
        if (reviewing || !actionable() || pending != 0) return;
        reviewing = true;
        page = 0;
        build();
    }
    private void turnPage(int delta) {
        page = Math.clamp(page + delta, 0, pages - 1);
        build();
    }

    @Override public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        if (dy == 0 || pending > 0) return false;
        int d = dy < 0 ? 1 : -1;
        if (reviewing || mx >= layout.split() && pages > 1) turnPage(d);
        else move(d);
        return true;
    }

    @Override public boolean keyReleased(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) enterHeld = false;
        return super.keyReleased(key, scan, mods);
    }

    @Override public boolean keyPressed(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_ESCAPE) { onClose(); return true; }
        if (pending > 0) return true;
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            if (enterHeld) return true;
            enterHeld = true;
        }
        if (reviewing) {
            if (key == GLFW.GLFW_KEY_PAGE_UP || key == GLFW.GLFW_KEY_PAGE_DOWN) {
                turnPage(key == GLFW.GLFW_KEY_PAGE_UP ? -1 : 1);
                return true;
            }
            return super.keyPressed(key, scan, mods);
        }
        switch (key) {
            case GLFW.GLFW_KEY_1, GLFW.GLFW_KEY_2, GLFW.GLFW_KEY_3, GLFW.GLFW_KEY_4, GLFW.GLFW_KEY_5 ->
                    tab(key - GLFW.GLFW_KEY_1);
            case GLFW.GLFW_KEY_UP -> move(-1);
            case GLFW.GLFW_KEY_DOWN -> move(1);
            case GLFW.GLFW_KEY_HOME -> choose(0);
            case GLFW.GLFW_KEY_END -> choose(book.count() - 1);
            case GLFW.GLFW_KEY_PAGE_UP -> { if (hasShiftDown()) turnPage(-1); else move(-layout.rows()); }
            case GLFW.GLFW_KEY_PAGE_DOWN -> { if (hasShiftDown()) turnPage(1); else move(layout.rows()); }
            case GLFW.GLFW_KEY_LEFT -> tab(Math.floorMod(book.tab() - 1, TABS.length));
            case GLFW.GLFW_KEY_RIGHT -> tab((book.tab() + 1) % TABS.length);
            case GLFW.GLFW_KEY_R -> send(Request.REFRESH, book.tab(), absolute());
            case GLFW.GLFW_KEY_D -> { if (!uncertain) decision(hasShiftDown() ? -1 : 1); }
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> {
                if (getFocused() != null && children().contains(getFocused())) return super.keyPressed(key, scan, mods);
                review();
            }
            default -> { return super.keyPressed(key, scan, mods); }
        }
        return true;
    }

    @Override public void tick() {
        if (flash > 0) flash--;
        if (pending > 0 && ++pending > 120) {
            pending = 0;
            reviewing = false;
            uncertain = sent == Request.COMMIT || uncertain;
            notice = "No reply. Refresh to verify.";
            flash = 180;
            build();
        }
    }

    @Override public void onClose() {
        if (reviewing && pending == 0) {
            reviewing = false;
            page = 0;
            build();
        } else {
            send(Request.CLOSE, book.tab(), absolute());
            super.onClose();
        }
    }

    @Override public boolean isPauseScreen() { return false; }
}

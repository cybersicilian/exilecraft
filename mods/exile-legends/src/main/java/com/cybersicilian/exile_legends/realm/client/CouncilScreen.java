package com.cybersicilian.exile_legends.realm.client;

import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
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
import static com.cybersicilian.exile_core.ui.client.dusk.DuskArt.opaque;

/** The map stays on the desk. Browsing and reading are local within each window, and only a reviewed line can sign. */
public final class CouncilScreen extends Screen {
    private static final String[] TABS = {"Towns", "Roads", "Titles", "Court", "Offices"};
    private Book book;
    private CouncilLayout layout;
    private final int[] cursors = new int[Tab.values().length];
    private int top, focus, page, pages, pending, flash;
    private String notice;
    private boolean reviewing;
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
        book = b;
        focus = b.focus() - b.first();
        cursors[b.tab()] = b.focus();
        page = pending = 0;
        reviewing = false;
        notice = b.notice();
        flash = notice.isEmpty() ? 0 : 110;
    }

    @Override protected void init() {
        layout = CouncilLayout.fit(width, height);
        build();
    }

    private Line line() { return book.lines().get(focus); }
    private int step() { return font.lineHeight + 1; }
    private int lines() { return layout.detailLines(reviewing, step()); }
    private int absolute() { return book.first() + focus; }
    private boolean actionable() { return !line().verb().isEmpty(); }

    private String fit(String s, int w) {
        return font.width(s) <= w ? s : font.plainSubstrByWidth(s, Math.max(0, w - font.width("…"))) + "…";
    }

    private void build() {
        setFocused(null);
        clearWidgets();
        var full = CouncilLayout.fit(width, height);
        int depth = book.lines().stream().mapToInt(row -> font.split(Component.literal(
                row.title() + " · " + row.figure() + "\n" + row.detail()), full.detailWidth(false) - 12).size()).max().orElse(1);
        var l = layout = full.compact(book.lines().size(), depth * step());
        top = CouncilLayout.reveal(top, focus, l.rows(), book.lines().size());
        String heading = line().title() + " · " + line().figure();
        String body = heading + "\n" + line().detail();
        text = font.split(Component.literal(body), l.detailWidth(reviewing) - 12);
        pages = Math.max(1, Math.ceilDiv(text.size(), lines()));
        page = Math.clamp(page, 0, pages - 1);
        button(l.right() - 17, l.y() + 5, 17, 16, "×", reviewing ? "Cancel Review" : "Close", false, this::onClose);
        if (book.token() == 0) return;
        if (!reviewing) {
            button(l.right() - 37, l.y() + 5, 17, 16, "R", "Refresh (R)", false,
                    () -> send(Request.REFRESH, book.tab(), absolute()));
            for (int i = 0; i < TABS.length; i++) {
                int index = i;
                int start = l.left() + l.inner() * i / TABS.length;
                int end = l.left() + l.inner() * (i + 1) / TABS.length;
                button(start, l.y() + 24, end - start - 1, 18, TABS[i], TABS[i] + " (" + (i + 1) + ")", i == book.tab(), () -> tab(index));
            }
            for (int i = top; i < Math.min(book.lines().size(), top + l.rows()); i++) {
                var row = book.lines().get(i);
                int index = i;
                Press p = new Press(l.left(), l.body() + (i - top) * l.rowHeight(), l.split() - l.left() - 3,
                        l.rowHeight() - 1, row.title(), row.title() + ", " + row.figure() + ". " + row.detail(),
                        i == focus, () -> choose(book.first() + index));
                p.row = row;
                addRenderableWidget(p);
            }
            var prev = button(l.left(), l.footer(), 23, 18, "‹", "Previous Page", false, () -> move(-l.rows()));
            var next = button(l.split() - 26, l.footer(), 23, 18, "›", "Next Page", false, () -> move(l.rows()));
            prev.active = absolute() > 0;
            next.active = absolute() + 1 < book.count();
            if (actionable()) button(l.detailX(false), l.footer(), l.detailWidth(false), 18,
                    line().verb() + " …", "Review " + line().verb(), true, this::review);
        } else {
            Press back = button(l.left(), l.footer(), l.split() - l.left() - 3, 18, "Cancel", "Cancel", false, this::onClose);
            setFocused(back);
            boolean more = page + 1 < pages;
            button(l.split() + 3, l.footer(), l.right() - l.split() - 3, 18, more ? "Read On" : "Confirm",
                    more ? "Read On" : "Confirm " + line().verb() + ". " + body, true,
                    () -> { if (more) turnPage(1); else send(Request.COMMIT, book.tab(), absolute()); });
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

        Press(int x, int y, int w, int h, String label, String name, boolean selected, Runnable action) {
            super(x, y, w, h, Component.literal(name));
            this.label = label;
            this.selected = selected;
            this.action = action;
        }
        @Override public void onPress() { if (pending == 0 || label.equals("×")) action.run(); }
        @Override protected void updateWidgetNarration(NarrationElementOutput out) { defaultButtonNarrationText(out); }
        @Override protected void renderWidget(GuiGraphics g, int mx, int my, float partial) {
            int x = getX(), y = getY(), w = getWidth(), h = getHeight(), cy = y + h / 2;
            boolean lit = isHoveredOrFocused() && active;
            int ink = opaque(!active ? Dusk.MUTED : selected || lit ? Dusk.GILT_HI : Dusk.TEXT);
            int bg = opaque(lit || selected ? Dusk.BUTTON_LIT : row == null ? Dusk.BUTTON : Dusk.BUTTON_DARK);
            g.fill(x, y, x + w, y + h, bg);
            if (lit || selected || row == null && !active) DuskArt.box(g, x, y, w, h, opaque(lit ? Dusk.GILT_HI : selected ? Dusk.GILT : Dusk.LINE));
            if (selected && row == null) g.fill(x + 1, y + h - 3, x + w - 1, y + h - 1, opaque(Dusk.GILT_HI));
            if (selected && row != null) g.fill(x + 1, y + 1, x + 3, y + h - 1, opaque(Dusk.GILT_HI));
            if (row == null) {
                g.drawCenteredString(font, fit(label, w - 6), x + w / 2, cy - 4, ink);
            } else {
                if (!row.verb().isEmpty()) DuskArt.diamond(g, x + 7, cy, 2, opaque(Dusk.GILT));
                String metric = fit(row.figure(), w * 42 / 100);
                int valueX = x + w - 5 - font.width(metric);
                g.drawString(font, fit(row.title(), valueX - x - 16), x + 12, cy - 4, ink);
                g.drawString(font, metric, valueX, cy - 4, opaque(Dusk.GILT_HI));
            }
        }
    }

    @Override public void renderBackground(GuiGraphics g, int mx, int my, float partial) {
        var l = layout;
        g.fill(0, 0, width, height, 0xA0100A06);
        DuskArt.panel(g, l.x(), l.y(), l.width(), l.height(), 252);
        String heading = pending > 0 ? "Waiting for the Council…" : reviewing ? "Review · " + line().verb()
                : flash > 0 ? notice : book.banner();
        int crest = l.left() + 7, crown = l.y() + 6;
        int gold = opaque(Dusk.GILT_HI);
        for (int i = 0; i < 13; i++) {
            int r = Math.min(5, 12 - i);
            g.fill(crest - r, crown + i, crest + r + 1, crown + i + 1, gold);
            if (r > 1 && i > 0) g.fill(crest - r + 1, crown + i, crest + r, crown + i + 1, 0xFF723041);
        }
        DuskArt.diamond(g, crest, crown + 5, 2, gold);
        g.drawString(font, fit(heading, l.inner() - 58), l.left() + 17, l.y() + 9, opaque(Dusk.GILT_HI));
        if (!reviewing) {
            g.drawCenteredString(font, (absolute() + 1) + " / " + book.count(),
                    (l.left() + l.split()) / 2, l.footer() + 5, opaque(Dusk.TEXT));
            if (!actionable()) g.drawCenteredString(font, "Read Only", (l.split() + l.right()) / 2,
                    l.footer() + 5, opaque(Dusk.MUTED));
        }
        int x = l.detailX(reviewing), y = l.detailY(reviewing);
        DuskArt.slot(g, x, y, l.detailWidth(reviewing), l.footer() - y - 3);
        for (int i = 0; i < lines() && page * lines() + i < text.size(); i++) {
            int at = page * lines() + i;
            g.drawString(font, text.get(at), x + 6, y + 5 + i * step(), opaque(at == 0 ? Dusk.GILT_HI : Dusk.TEXT));
        }
        if (pages > 1) g.drawCenteredString(font, (page + 1) + " / " + pages, (x + l.right()) / 2,
                l.footer() - 17, opaque(Dusk.TEXT));
    }

    @Override public Component getNarrationMessage() {
        return Component.literal((reviewing ? "Review " + line().verb() : book.banner() + ". " + TABS[book.tab()])
                + ". " + notice + ". " + line().title() + ". " + line().figure() + ". " + line().detail());
    }

    private void send(Request r, int tab, int index) {
        if (book.token() == 0 || pending != 0 && r != Request.CLOSE) return;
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
        if (reviewing || !actionable()) return;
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

    @Override public boolean keyPressed(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_ESCAPE) { onClose(); return true; }
        if (pending > 0) return true;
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
            notice = "No reply. Reopen the Council to verify.";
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

package com.cybersicilian.exile_command.client;

import static com.cybersicilian.exile_command.client.TownGrid.*;
import static com.cybersicilian.exile_command.client.TownInk.announce;
import static com.cybersicilian.exile_command.client.TownInk.word;

import com.cybersicilian.exile_command.client.MarketGrid.Action;
import com.cybersicilian.exile_command.net.TradeNetwork;
import com.cybersicilian.exile_command.net.TradeNetwork.Row;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/** A detail of Goods, also available at the post with M. It retains its own filter and the source row. */
final class TradePage {
    private static TradeNetwork.Book book = TradeNetwork.Book.NONE;
    private static long revision;
    private final TacticalScreen screen;
    private final TableIntent<Row, String> intent = new TableIntent<>(Row::good);
    private final TableSearch<Row> general = new TableSearch<>(r -> SupplyTable.query(r.good()), this::filter);
    private final TableSearch<Row> linked = new TableSearch<>(r -> SupplyTable.query(r.good()), this::filter);
    TableSearch<Row> find = general;
    private String focus = "", saved = "";
    private boolean keyboard, returning, waiting;
    private int scroll, savedScroll, age, held = -1;
    private long painted = -1, requested;
    boolean open;

    TradePage(TacticalScreen screen) { this.screen = screen; }

    static void received(TradeNetwork.Book msg) {
        if (TacticalView.active) { book = msg; revision++; }
    }

    static void end() { book = TradeNetwork.Book.NONE; revision++; }

    private List<Row> rows() { return find.rows(book.rows()); }

    private void filter() {
        scroll = 0;
        focus = rows().isEmpty() ? "" : rows().getFirst().good();
        keyboard = true;
        intent.reset();
    }

    void close() {
        if (!open) return;
        find.blur();
        if (find == general) {
            saved = focus;
            savedScroll = scroll;
        }
        open = false;
        held = -1;
        intent.reset();
    }

    void show(String good) {
        if (screen.planning) return;
        screen.closeTools();
        returning = screen.townPage.watching(TownPage.Tab.GOODS);
        screen.townPage.close();
        find = good.isEmpty() ? general : linked;
        if (find == linked) find.clear();
        focus = good.isEmpty() ? saved : good;
        scroll = good.isEmpty() ? savedScroll : 0;
        keyboard = false;
        painted = -1;
        open = true;
        ask();
    }

    void toggle() {
        if (!open) show("");
        else {
            close();
            if (returning) screen.townPage.restoreGoods();
        }
    }

    void tick() {
        if (open && ++age >= 200) ask();
    }

    private void ask() { request(new TradeNetwork.Order("", 0, 0)); }

    private void request(TradeNetwork.Order order) {
        requested = revision;
        waiting = true;
        age = 0;
        if (Minecraft.getInstance().getConnection() != null) PacketDistributor.sendToServer(order);
    }

    private void act(Row row, Action action) {
        if (action == Action.NAME) {
            screen.townPage.inspectGood(row.good());
            return;
        }
        if (action == Action.DETAILS) return;
        if (painted != revision || waiting) {
            screen.toast(word(waiting ? "wait" : "changed"));
            return;
        }
        if (!book.maySign()) { screen.toast(word("view_only")); return; }
        TradeReserve.proposal(row, action, Screen.hasShiftDown(), book.maySign(), waiting).ifPresent(this::request);
    }

    private TownGrid grid() { return TownGrid.fit(screen.width); }
    private int left() { return grid().left(screen.width); }
    private int top() { return ledgerTop(screen.height) + PAD + HEAD + grid().tabHeight(screen.height) + 2; }

    private TableWindow window() {
        return TableWindow.aboveTools(rows().size(), screen.height, top() + PAD + 2 + 2 * ROW, ROW, 15);
    }

    private int selected() {
        if (!focus.isEmpty()) for (int i = 0; i < rows().size(); i++) if (rows().get(i).good().equals(focus)) return i;
        return -1;
    }

    void released(int key) { if (key == held) held = -1; }

    boolean key(int key) {
        if (key == GLFW.GLFW_KEY_M || open && key == GLFW.GLFW_KEY_ESCAPE) {
            toggle();
            return true;
        }
        if (!open || rows().isEmpty()) return false;
        int index = selected();
        var view = window();
        int dir = TableWindow.step(key, view.rows());
        if (dir != 0) {
            index = index < 0 ? view.clamp(scroll) : Math.clamp(index + dir, 0, view.size() - 1);
            keyboard = true;
            var row = rows().get(index);
            focus = row.good();
            scroll = view.reveal(scroll, index);
            announce(TradeTable.describe(book, row));
            return true;
        }
        Action action = switch (key) {
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> Action.COVER;
            case GLFW.GLFW_KEY_EQUAL, GLFW.GLFW_KEY_KP_ADD -> Action.RAISE;
            case GLFW.GLFW_KEY_MINUS, GLFW.GLFW_KEY_KP_SUBTRACT -> Action.LOWER;
            case GLFW.GLFW_KEY_LEFT -> Action.NAME;
            default -> null;
        };
        if (action == null) return false;
        if (held == -1 && TableIntent.selected(index, scroll, view.rows(), view.size())) {
            held = key;
            act(rows().get(index), action);
        }
        return true;
    }

    int height() { return top() - ledgerTop(screen.height) + ROW * (window().rows() + 2) + PAD + 2; }

    boolean contains(double x, double y) {
        return open && x >= left() && x < left() + grid().outer() && y >= ledgerTop(screen.height) && y < ledgerTop(screen.height) + height();
    }

    boolean scroll(double x, double y, double delta) {
        if (!contains(x, y)) return false;
        if (delta != 0) scroll = window().clamp(scroll + (delta < 0 ? 1 : -1));
        focus = "";
        keyboard = false;
        return true;
    }

    private TownPage.Tab previous() { return returning ? TownPage.Tab.GOODS : null; }

    boolean click(double x, double y, int button) {
        if (!contains(x, y)) return false;
        if (screen.townPage.hitFrame(x, y, button, true, previous())) return true;
        var grid = new MarketGrid(grid().width());
        int dx = (int) x - left() - PAD;
        if (dx < 0 || dx >= grid.width()) return true;
        if (y >= top() && y < top() + ROW && dx < grid.nameEnd()) {
            if (button == 0) find.start();
            else if (button == 1) find.clear();
            return true;
        }
        int i = window().hit(scroll, y, top() + ROW, ROW);
        if (i < 0 || button > 1) return true;
        Row row = rows().get(i);
        keyboard = false;
        if (!intent.accept(i, row)) { screen.toast(word("pick_again")); return true; }
        focus = row.good();
        act(row, grid.action(dx, button));
        return true;
    }

    void render(GuiGraphics g, Font font, int mx, int my) {
        if (!open) return;
        var view = window();
        int index = selected();
        scroll = painted == revision ? view.clamp(scroll) : view.reveal(scroll, index);
        if (waiting && requested != revision) {
            waiting = false;
            if (book.stale()) screen.toast(word("changed"));
            else if (find == linked && !find.filtered() && !focus.isEmpty() && index < 0)
                screen.toast(word("missing_line"));
        }
        painted = revision;
        int cx = left() + PAD;
        int top = screen.townPage.frame(g, font, mx, my, height(), TownPage.Tab.GOODS, previous());
        int hover = mx >= cx && mx < cx + grid().width() ? view.hit(scroll, my, top + ROW, ROW) : -1;
        intent.paint(rows(), scroll, view.rows(), hover, mx, my);
        TradeTable.draw(g, font, cx, top, grid().width(), scroll, view.rows(), book, rows(), find,
                index, keyboard, hover, mx, my, waiting);
    }
}

package com.cybersicilian.exile_command.client;

import static com.cybersicilian.exile_command.client.SupplyTable.msg;
import com.cybersicilian.exile_command.net.TradeNetwork;
import com.cybersicilian.exile_command.net.TradeNetwork.Row;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * M or a row in Goods. The keep column retains its +/- and Shift shortcuts. A shielded shift raises
 * the existing floor to cover the household target and one workshop shift, never lowering a larger order.
 * No import, purchase or production happens here. The server must acknowledge every change.
 */
final class TradePage {
    static final int STEP = 16;
    private static final int WIDTH = 308, PAD = 5, ROW = 18, Y = 34;
    private static final int STOCK = 92, TARGET = 129, KEEP = 166, PLAN = 205, FLOW = 244, END = WIDTH - 2 * PAD;
    private static final int BG = 0xEB101418, HEAD = 0xFF2A2218, LINE = 0x30FFFFFF, HOVER = 0x30FFFFFF,
            TEXT = 0xFFE8E8E8, GOLD = 0xFFFFD27F, IN = 0xFF79DE79, DIM = 0xFFB4B4B4;
    private static TradeNetwork.Book book = TradeNetwork.Book.NONE;
    private final TacticalScreen screen;
    private String focus = "";
    private boolean keyboard;
    private boolean returning;
    final TableSearch<Row> find = new TableSearch<>(Row::good, this::filter);
    private int scroll, age;
    private TradeNetwork.Book shown;
    boolean open;

    TradePage(TacticalScreen screen) { this.screen = screen; }

    static void received(TradeNetwork.Book msg) {
        if (TacticalView.active) book = msg;
    }

    static void end() { book = TradeNetwork.Book.NONE; }

    private List<Row> rows() { return find.rows(book.rows()); }

    private void filter() {
        scroll = 0;
        focus = rows().isEmpty() ? "" : rows().getFirst().good();
        keyboard = true;
    }

    void close() { open = false; find.blur(); }

    void show(String good) {
        screen.closeTools();
        screen.townPage.open = false;
        keyboard = false;
        returning = !good.isEmpty();
        if (returning) {
            find.clear();
            focus = good;
        }
        shown = null;
        open = true;
        age = 0;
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
        if (open && ++age % 200 == 0) ask();
    }

    private static void ask() { send(new TradeNetwork.Order("", 0, 0)); }
    private static void send(TradeNetwork.Order order) {
        if (Minecraft.getInstance().getConnection() != null) PacketDistributor.sendToServer(order);
    }

    private static void set(Row r, int keep) {
        if (book.maySign() && keep != r.keep()) send(new TradeNetwork.Order(r.good(), keep, r.keep()));
    }

    private static void adjust(Row r, boolean raise) {
        boolean shift = Screen.hasShiftDown();
        if (raise) set(r, shift ? TradeNetwork.KEEP_ALL : Math.min(TradeNetwork.KEEP_ALL, r.keep() + STEP));
        else set(r, shift || r.keep() >= TradeNetwork.KEEP_ALL ? 0 : Math.max(0, r.keep() - STEP));
    }

    private static void cover(Row r) {
        if (r.reserve() > Math.max(r.target(), r.keep())) set(r, r.reserve());
    }

    private TableWindow window() {
        return TableWindow.aboveTools(rows().size(), screen.height, Y + 2 * PAD + 2 * ROW, ROW, 11);
    }

    private int selected() {
        for (int i = 0; i < rows().size(); i++) if (rows().get(i).good().equals(focus)) return i;
        return -1;
    }

    boolean key(int key) {
        if (key == GLFW.GLFW_KEY_M || (open && key == GLFW.GLFW_KEY_ESCAPE)) {
            toggle();
            return true;
        }
        if (!open || rows().isEmpty()) return false;
        int index = selected();
        var view = window();
        int dir = switch (key) {
            case GLFW.GLFW_KEY_DOWN -> 1;
            case GLFW.GLFW_KEY_UP -> -1;
            case GLFW.GLFW_KEY_PAGE_DOWN -> view.rows();
            case GLFW.GLFW_KEY_PAGE_UP -> -view.rows();
            default -> 0;
        };
        if (dir != 0) {
            index = index < 0 ? view.clamp(scroll) : Math.clamp(index + dir, 0, view.size() - 1);
            keyboard = true;
            focus = rows().get(index).good();
            scroll = view.reveal(scroll, index);
            return true;
        }
        if (index < 0) return false;
        var row = rows().get(index);
        switch (key) {
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> cover(row);
            case GLFW.GLFW_KEY_EQUAL, GLFW.GLFW_KEY_KP_ADD -> adjust(row, true);
            case GLFW.GLFW_KEY_MINUS, GLFW.GLFW_KEY_KP_SUBTRACT -> adjust(row, false);
            default -> { return false; }
        }
        return true;
    }

    private int left() { return (screen.width - WIDTH) / 2; }
    private int height() { return ROW * (window().rows() + 2) + PAD * 2; }

    boolean contains(double x, double y) {
        return open && x >= left() && x < left() + WIDTH && y >= Y && y < Y + height();
    }

    boolean scroll(double x, double y, double delta) {
        if (!contains(x, y)) return false;
        if (delta != 0) scroll = window().clamp(scroll + (delta < 0 ? 1 : -1));
        focus = "";
        return true;
    }

    boolean click(double x, double y, int button) {
        if (!contains(x, y)) return false;
        if (y >= Y + PAD && y < Y + PAD + ROW && x < left() + PAD + STOCK) {
            if (button == 0) find.start();
            else if (button == 1) find.clear();
            return true;
        }
        int i = window().hit(scroll, y, Y + PAD + ROW, ROW);
        if (i < 0 || button > 1) return true;
        Row row = rows().get(i);
        keyboard = false;
        focus = row.good();
        double dx = x - left() - PAD;
        if (dx >= KEEP && dx < PLAN) adjust(row, button == 0);
        if (dx >= PLAN && dx < FLOW && button == 0) cover(row);
        return true;
    }

    private static void cell(GuiGraphics g, Font font, int x, int y, String text, int width, int color) {
        String fit = font.width(text) <= width - 3 ? text : font.plainSubstrByWidth(text, width - 3 - font.width("…")) + "…";
        g.drawString(font, fit, x + 1, y + 5, color);
    }

    void render(GuiGraphics g, Font font, int mouseX, int mouseY) {
        if (!open) return;
        int x = left(), cx = x + PAD, cy = Y + PAD;
        var view = window();
        int selected = selected();
        scroll = shown == book ? view.clamp(scroll) : view.reveal(scroll, selected);
        if (shown != book && book.stale()) screen.toast(msg("changed", "Order declined. Check the latest figures."));
        shown = book;
        int foot = cy + ROW * (view.rows() + 1);
        g.fill(x, Y, x + WIDTH, Y + height(), BG);
        g.renderOutline(x, Y, WIDTH, height(), 0x60FFD27F);
        g.fill(cx - 1, cy, cx + END + 1, cy + ROW - 1, HEAD);
        int[] edges = {0, STOCK, TARGET, KEEP, PLAN, FLOW, END};
        String[] labels = {find.title("Trade"), "Stock", "Wants", "Keep", "Cover", "Out / In"};
        for (int i = 0; i < labels.length; i++) cell(g, font, cx + edges[i], cy, labels[i], edges[i + 1] - edges[i], GOLD);
        SupplyTable.findHint(g, font, find, mouseX, mouseY, cx, cy, STOCK, ROW);
        int end = Math.min(view.size(), scroll + view.rows());
        if (view.size() == 0) {
            String key = book.links() < 0 ? "trade.exile_command.no_town" : "trade.exile_command.no_goods";
            g.drawString(font, find.filtered() ? msg("empty", "No matching goods. Esc clears the filter.")
                    : Component.translatable(key), cx + 2, cy + ROW + 5, DIM);
        }
        boolean over = contains(mouseX, mouseY);
        int hover = over ? view.hit(scroll, mouseY, cy + ROW, ROW) : -1;
        for (int i = scroll; i < end; i++) {
            Row r = rows().get(i);
            int y = cy + ROW * (i - scroll + 1);
            if (i == hover) g.fill(cx, y, cx + END, y + ROW, HOVER);
            if (i == selected) g.renderOutline(cx, y, END, ROW, GOLD);
            g.fill(cx, y + ROW - 1, cx + END, y + ROW, LINE);
            ResourceLocation icon = ResourceLocation.tryParse(r.icon());
            if (icon != null && BuiltInRegistries.ITEM.containsKey(icon))
                g.renderItem(new ItemStack(BuiltInRegistries.ITEM.get(icon)), cx + 1, y + 1);
            cell(g, font, cx + 19, y, SupplyTable.label(r.good()).getString(), STOCK - 19, TEXT);
            cell(g, font, cx + STOCK, y, Integer.toString(r.stock()), TARGET - STOCK, r.supply() > 0 ? GOLD : TEXT);
            cell(g, font, cx + TARGET, y, Integer.toString(r.target()), KEEP - TARGET, DIM);
            cell(g, font, cx + KEEP, y, keepText(r.keep()), PLAN - KEEP, r.keep() > 0 ? GOLD : DIM);
            boolean raise = book.maySign() && r.reserve() > Math.max(r.keep(), r.target());
            if (raise) g.fill(cx + PLAN, y + 1, cx + FLOW - 1, y + ROW - 2, 0x60467650);
            String plan = r.reserve() <= r.target() ? "–" : raise ? "↑" + r.reserve() : "✔";
            cell(g, font, cx + PLAN, y, plan, FLOW - PLAN, raise ? IN : DIM);
            String flow = r.sent() == 0 && r.got() == 0 ? "–" : "-" + r.sent() + " +" + r.got();
            cell(g, font, cx + FLOW, y, flow, END - FLOW, TEXT);
        }
        if (book.links() < 0) return;
        String roads = "↔ " + book.links() + "   × " + book.closed() + "   ◆ " + book.tolled();
        cell(g, font, cx, foot, roads, 107, TEXT);
        String hint = !book.maySign() ? "View Only" : book.closed() + book.tolled() > 0 ? "Council · Roads" : "↑ Cover a Shift";
        cell(g, font, cx + 109, foot, hint, 111, GOLD);
        String range = (view.size() > 0 ? scroll + 1 : 0) + "–" + end + "/" + view.size();
        g.drawString(font, range, cx + END - font.width(range) - 2, foot + 5, DIM);
        if (over && mouseY >= foot) {
            g.renderComponentTooltip(font, List.of(
                    msg("roads", "%s links · %s shut · %s tolled", book.links(), book.closed(), book.tolled()),
                    msg("law", "For border terms, crouch and use the top of a Survey Desk."),
                    book.linked() ? msg("linked", "Caravan flows are excluded from Out / In.")
                            : msg("local", "Out / In shows yesterday’s local shipments.")), mouseX, mouseY);
        } else if (hover >= 0 || keyboard && !over && selected >= scroll && selected < end) {
            int idx = hover >= 0 ? hover : selected;
            Row r = rows().get(idx);
            List<Component> tip = new ArrayList<>();
            tip.add(msg("row", "%s · %s held / %s wanted", SupplyTable.label(r.good()), r.stock(), r.target()));
            if (book.maySign()) {
                tip.add(msg("floor", "Keep %s · click +16, right-click −16", keepText(r.keep())));
                tip.add(msg("all", "Shift + left keeps all. Shift + right clears."));
            } else tip.add(msg("readonly", "The founder or a house officer sets reserves."));
            tip.add(msg("shift", "Shift reserve · %s for households and one shift", r.reserve()));
            if (book.maySign()) tip.add(msg("limit", "Cover or Enter protects stock. It buys nothing."));
            if (r.supply() > 0) tip.add(msg("supply", "Export Post shortage estimate · %s", r.supply()));
            if (r.incomingTenths() > 0) tip.add(msg("inbound", "In transit · %s, due on arrival",
                    r.incomingTenths() / 10 + "." + r.incomingTenths() % 10));
            tip.add(Component.translatable("trade.exile_command.day_row", r.sent(), r.got()));
            if (book.linked()) tip.add(msg("linked", "Caravan flows are excluded from Out / In."));
            g.renderComponentTooltip(font, tip, hover >= 0 ? mouseX : cx + PLAN, hover >= 0 ? mouseY : cy + ROW * (idx - scroll + 1));
        }
    }

    private static String keepText(int keep) {
        return keep == 0 ? "–" : keep >= TradeNetwork.KEEP_ALL ? "All" : Integer.toString(keep);
    }
}

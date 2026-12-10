package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile_command.net.TradeNetwork;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * Trade orders from the post (docs/plans/command-post-rts.md phase 8, #1926; M, or the strategy bar's barrel): a table
 * of the town's goods, one row each, with what the stores hold, what the town wants, its keep level and what went out
 * and came in along its links on the last day. Clicking a row's keep raises it by {@link #STEP} (right-click lowers
 * it); shift-click keeps every unit back, shift-right-click clears it. A keep level holds that much of the good back
 * from the next day's trade, so the town sends only what it has above both it and its wants. Words wait on hover.
 */
final class TradePage {
    /** How much one click moves a keep level. */
    static final int STEP = 16;
    private static final int ROW = 18, PAD = 4, ICON = 20, NUM = 36, KEEP = 44, DAY = 52, Y = 36;
    private static final int WIDTH = PAD * 2 + ICON + NUM * 2 + KEEP + DAY;
    private static final int BG = 0xD0101418, HEAD = 0xFF2A2218, LINE = 0x30FFFFFF, HOVER = 0x30FFFFFF, TEXT = 0xFFE8E8E8,
            KEPT = 0xFFFFD27F, OUT = 0xFFFF8A65, IN = 0xFF55DD55, DIM = 0xFF909090;
    private static final int COL_GOOD = 0, COL_STOCK = 1, COL_WANTS = 2, COL_KEEP = 3, COL_DAY = 4, NONE = -1;
    /** Rows: the header, and nowhere on the page. */
    private static final int HEADER = -1, AWAY = -2;

    private static TradeNetwork.Book book = TradeNetwork.Book.NONE;

    private final TacticalScreen screen;
    /** The page is out (M). */
    boolean open;

    TradePage(TacticalScreen screen) {
        this.screen = screen;
    }

    /** The server's book, kept while a view is open. */
    static void received(TradeNetwork.Book msg) {
        if (TacticalView.active) book = msg;
    }

    /** The view closed: forget the town's goods. */
    static void end() {
        book = TradeNetwork.Book.NONE;
    }

    /** Opens or closes the page; opening asks the server for the town's goods. */
    void toggle() {
        open = !open;
        if (open) send("", 0);
    }

    boolean key(int key) {
        if (key == GLFW.GLFW_KEY_M) {
            toggle();
            return true;
        }
        if (key == GLFW.GLFW_KEY_ESCAPE && open) {
            open = false;
            return true;
        }
        return false;
    }

    private int x0() {
        return (screen.width - WIDTH) / 2;
    }

    private int height() {
        return ROW * (Math.max(1, book.rows().size()) + 1) + PAD * 2;
    }

    boolean contains(double x, double y) {
        return open && x >= x0() && x < x0() + WIDTH && y >= Y && y < Y + height();
    }

    /** A click on the page: a row's keep cell sets its keep level; anywhere else on it is the page's. */
    boolean click(double x, double y, int button) {
        if (!contains(x, y)) return false;
        int row = rowAt(y);
        if (row < 0 || row >= book.rows().size() || column(x) != COL_KEEP) return true;
        TradeNetwork.Row r = book.rows().get(row);
        boolean shift = Screen.hasShiftDown();
        int keep;
        if (button == 0) keep = shift ? TradeNetwork.KEEP_ALL : r.keep() >= TradeNetwork.KEEP_ALL ? r.keep() : r.keep() + STEP;
        else if (button == 1) keep = shift || r.keep() >= TradeNetwork.KEEP_ALL ? 0 : Math.max(0, r.keep() - STEP);
        else return true;
        if (keep != r.keep()) send(r.good(), keep);
        return true;
    }

    private static void send(String good, int keep) {
        if (Minecraft.getInstance().getConnection() != null) PacketDistributor.sendToServer(new TradeNetwork.Order(good, keep));
    }

    /** The row under {@code y}: {@link #AWAY} above the page, {@link #HEADER}, a row's index, or past the last. */
    private int rowAt(double y) {
        int dy = (int) Math.floor(y - Y - PAD);
        return dy < 0 ? AWAY : dy / ROW - 1;
    }

    /** The column under {@code x}. */
    private int column(double x) {
        int dx = (int) (x - x0() - PAD);
        int[] edges = {ICON, ICON + NUM, ICON + NUM * 2, ICON + NUM * 2 + KEEP, ICON + NUM * 2 + KEEP + DAY};
        for (int i = 0; i < edges.length; i++) if (dx >= 0 && dx < edges[i]) return i;
        return NONE;
    }

    // --- drawing ---

    void render(GuiGraphics g, Font font, int mouseX, int mouseY) {
        if (!open) return;
        int x = x0(), y = Y;
        g.fill(x, y, x + WIDTH, y + height(), BG);
        int cx = x + PAD, cy = y + PAD;
        g.fill(cx - 1, cy, x + WIDTH - PAD + 1, cy + ROW - 1, HEAD);
        DefenceIcons.small(g, new ItemStack(Items.FILLED_MAP), cx + 2, cy + 5);
        g.drawString(font, book.links() < 0 ? "-" : Integer.toString(book.links()), cx + 11, cy + 5, TEXT);
        header(g, new ItemStack(Items.BARREL), cx + ICON, cy);
        header(g, new ItemStack(Items.WRITABLE_BOOK), cx + ICON + NUM, cy);
        header(g, new ItemStack(Items.CHEST), cx + ICON + NUM * 2, cy);
        header(g, new ItemStack(Items.CLOCK), cx + ICON + NUM * 2 + KEEP, cy);
        List<TradeNetwork.Row> rows = book.rows();
        if (rows.isEmpty()) {
            String key = book.links() < 0 ? "trade.exile_command.no_town" : "trade.exile_command.no_goods";
            g.drawString(font, Component.translatable(key), cx + 2, cy + ROW + 5, DIM);
        }
        int hoverRow = contains(mouseX, mouseY) ? rowAt(mouseY) : AWAY, hoverCol = column(mouseX);
        for (int i = 0; i < rows.size(); i++) {
            TradeNetwork.Row r = rows.get(i);
            int ry = cy + ROW * (i + 1);
            g.fill(cx - 1, ry + ROW - 1, x + WIDTH - PAD + 1, ry + ROW, LINE);
            if (i == hoverRow && hoverCol == COL_KEEP) g.fill(cx + ICON + NUM * 2, ry, cx + ICON + NUM * 2 + KEEP, ry + ROW - 1, HOVER);
            icon(g, font, r, cx, ry);
            g.drawString(font, Integer.toString(r.stock()), cx + ICON + 2, ry + 5, TEXT);
            g.drawString(font, Integer.toString(r.target()), cx + ICON + NUM + 2, ry + 5, DIM);
            g.drawString(font, keepText(r.keep()), cx + ICON + NUM * 2 + 2, ry + 5, r.keep() > 0 ? KEPT : DIM);
            int dx = cx + ICON + NUM * 2 + KEEP + 2;
            if (r.sent() > 0) {
                String out = "-" + r.sent();
                g.drawString(font, out, dx, ry + 5, OUT);
                dx += font.width(out) + 4;
            }
            if (r.got() > 0) g.drawString(font, "+" + r.got(), dx, ry + 5, IN);
        }
        tooltip(g, font, hoverRow, hoverCol, mouseX, mouseY);
    }

    private static void header(GuiGraphics g, ItemStack icon, int x, int y) {
        DefenceIcons.small(g, icon, x + 2, y + 5);
    }

    /** The good's item, or its first letter when no item stands for it. */
    private static void icon(GuiGraphics g, Font font, TradeNetwork.Row r, int x, int y) {
        ResourceLocation id = r.icon().isEmpty() ? null : ResourceLocation.tryParse(r.icon());
        if (id != null && BuiltInRegistries.ITEM.containsKey(id)) {
            g.renderItem(new ItemStack(BuiltInRegistries.ITEM.get(id)), x, y + 1);
        } else {
            g.drawString(font, r.good().isEmpty() ? "?" : r.good().substring(0, 1).toUpperCase(Locale.ROOT), x + 5, y + 5, TEXT);
        }
    }

    private static String keepText(int keep) {
        if (keep <= 0) return "-";
        return keep >= TradeNetwork.KEEP_ALL ? Component.translatable("trade.exile_command.all").getString() : Integer.toString(keep);
    }

    /** Words on hover: a header's meaning, a good's name, or how its keep cell answers clicks. */
    private void tooltip(GuiGraphics g, Font font, int row, int col, int mouseX, int mouseY) {
        if (row == AWAY || col == NONE) return;
        List<Component> tip = new ArrayList<>();
        if (row == HEADER) {
            tip.add(Component.translatable(switch (col) {
                case COL_GOOD -> "trade.exile_command.links";
                case COL_STOCK -> "trade.exile_command.stock";
                case COL_WANTS -> "trade.exile_command.wants";
                case COL_KEEP -> "trade.exile_command.keep";
                default -> "trade.exile_command.day";
            }));
        } else if (row < book.rows().size()) {
            TradeNetwork.Row r = book.rows().get(row);
            tip.add(Component.translatable("exile_commons.good." + r.good()));
            if (col == COL_KEEP) tip.add(Component.translatable("trade.exile_command.keep_click", STEP));
            if (col == COL_DAY) tip.add(Component.translatable("trade.exile_command.day_row", r.sent(), r.got()));
        }
        if (!tip.isEmpty()) g.renderComponentTooltip(font, tip, mouseX, mouseY);
    }
}

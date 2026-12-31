package com.cybersicilian.exile_command.client;

import static com.cybersicilian.exile_command.client.SupplyTable.msg;
import static com.cybersicilian.exile_command.client.SupplyTable.number;
import static com.cybersicilian.exile_command.client.TownInk.*;

import com.cybersicilian.exile_command.net.TradeNetwork;
import com.cybersicilian.exile_command.net.TradeNetwork.Row;
import com.cybersicilian.exile_core.ui.client.dusk.CivicGlyph;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** The market sends whole stock and inbound quantities rounded separately for each local shipment. */
final class TradeTable {
    private TradeTable() {}

    static String keepText(int keep) {
        return keep == 0 ? "–" : keep >= TradeNetwork.KEEP_ALL
                ? Component.translatable("trade.exile_command.all").getString() : Integer.toString(keep);
    }

    static String flow(Row row) {
        if (row.sent() == 0 && row.got() == 0) return "–";
        return (row.sent() > 0 ? Integer.toString(row.sent()) : "–") + " / " + (row.got() > 0 ? "≈" + row.got() : "–");
    }

    static List<Component> describe(TradeNetwork.Book book, Row r) {
        return describe(book,r,false);
    }

    private static List<Component> describe(TradeNetwork.Book book, Row r, boolean waiting) {
        List<Component> tip = new ArrayList<>();
        tip.add(msg("row", "%s · %s held / %s wanted", SupplyTable.good(r.good()), r.stock(), r.target()));
        if (waiting) tip.add(word("wait"));
        else if (book.maySign()) {
            tip.add(msg("floor", "Keep %s · click +16, right-click −16", keepText(r.keep())));
            tip.add(msg("all", "Shift + left keeps all. Shift + right clears."));
        } else tip.add(msg("readonly", "The founder or a house officer sets reserves."));
        tip.add(msg("shift", "Shift reserve · %s for households and one shift", r.reserve()));
        if (book.maySign() && !waiting) tip.add(msg("limit", "Cover or Enter protects stock. It buys nothing."));
        if (r.supply() > 0) tip.add(msg("supply", "Export Post shortage estimate · %s", r.supply()));
        if (r.incomingTenths() > 0) tip.add(msg("inbound", "In transit · %s, due on arrival",
                r.incomingTenths() / 10 + "." + r.incomingTenths() % 10));
        tip.add(Component.translatable("trade.exile_command.day_row", r.sent(), "≈" + r.got()));
        tip.add(word("rounded"));
        tip.add(word("return_good"));
        if (book.linked()) tip.add(msg("linked", "Caravan flows are excluded from Out / In."));
        return tip;
    }

    static void draw(GuiGraphics g, Font f, int x, int top, int width, int first, int count, TradeNetwork.Book book,
                     List<Row> rows, TableSearch<Row> find, int focus, boolean keys, int hover, int mx, int my,
                     boolean waiting) {
        var col = new MarketGrid(width);
        int step = TownGrid.ROW, foot = top + (count + 1) * step, end = Math.min(first + count, rows.size());
        g.fill(x, top, x + width, top + step - 1, HEAD);
        CivicGlyph.TRADE.draw(g, x + 3, top + 3);
        label(g, f, find.title(word("trade").getString()), x + 18, top + 5, col.nameEnd() - 21, GOLD);
        number(g, f, x, top, col.nameEnd(), col.target(), word("stock").getString(), INK);
        number(g, f, x, top, col.target(), col.keep(), word("wants").getString(), INK);
        number(g, f, x, top, col.keep(), col.cover(), word("keep").getString(), GOLD);
        number(g, f, x, top, col.cover(), col.flow(), word("cover").getString(), GOLD);
        number(g, f, x, top, col.flow(), width, word("flow").getString(), INK);
        if (rows.isEmpty()) {
            String key = book.links() < 0 ? "trade.exile_command.no_town" : "trade.exile_command.no_goods";
            var line = waiting ? word("wait") : find.filtered() ? msg("empty", "No matching goods. Esc clears the filter.")
                    : Component.translatable(key);
            label(g, f, line.getString(), x + 3, top + step + 5, width - 6, DIM);
        }
        for (int i = first; i < end; i++) {
            var r = rows.get(i);
            boolean writable = book.maySign() && !waiting;
            int y = top + step * (i - first + 1);
            row(g, x, y, width, step - 1, i, i == hover, i == focus);
            var id = ResourceLocation.tryParse(r.icon());
            if (id != null && BuiltInRegistries.ITEM.containsKey(id)) icon(g, BuiltInRegistries.ITEM.get(id), x + 9, y + 8);
            else CivicGlyph.GOODS.draw(g, x + 3, y + 3);
            label(g, f, SupplyTable.good(r.good()), x + 19, y + 5, col.nameEnd() - 21, INK);
            number(g, f, x, y, col.nameEnd(), col.target(), Integer.toString(r.stock()), r.supply() > 0 ? WARN : INK);
            number(g, f, x, y, col.target(), col.keep(), Integer.toString(r.target()), INK);
            if (writable) {
                boolean hot = i == hover && mx >= x + col.keep() && mx < x + col.cover();
                g.fill(x + col.keep(), y + 1, x + col.cover() - 1, y + step - 2, hot ? SELECT : HEAD);
                g.drawString(f, "±", x + col.keep() + 3, y + 5, GOLD, false);
            }
            number(g, f, x, y, col.keep() + 9, col.cover(), keepText(r.keep()), r.keep() > 0 ? GOLD : DIM);
            boolean raise = TradeReserve.uncovered(r);
            if (raise && writable)
                g.fill(x + col.cover(), y + 1, x + col.flow() - 1, y + step - 2, HEAD);
            String cover = r.reserve() <= r.target() ? "–" : raise
                    ? (writable ? "↑" : "") + r.reserve() : "✔";
            number(g, f, x, y, col.cover(), col.flow(), cover, raise ? GOLD : GREEN);
            number(g, f, x, y, col.flow(), width, flow(r), r.got() > 0 ? PALE : INK);
        }
        if (book.links() < 0) return;
        g.fill(x, foot, x + width, foot + step - 1, HEAD);
        CivicGlyph.ROADS.draw(g, x + 4, foot + 3);
        String roads = book.links() + "   × " + book.closed() + "   ◆ " + book.tolled();
        label(g, f, roads, x + 19, foot + 5, width / 3 - 20, INK);
        String hint = waiting ? "wait" : !book.maySign() ? "view_only" : book.closed() + book.tolled() > 0 ? "roads" : "protect";
        label(g, f, word(hint).getString(), x + width / 3 + 4, foot + 5, width * 2 / 3 - 80, GOLD);
        String range = (rows.isEmpty() ? 0 : first + 1) + "–" + end + "/" + rows.size();
        number(g, f, x, foot, width - 76, width, range, DIM);
        if (mx >= x && mx < x + width && my >= foot && my < foot + step) {
            g.renderComponentTooltip(f, List.of(
                    msg("roads", "%s links · %s shut · %s tolled", book.links(), book.closed(), book.tolled()),
                    msg("law", "For border terms, crouch and use the top of a Survey Desk."),
                    book.linked() ? msg("linked", "Caravan flows are excluded from Out / In.")
                            : msg("local", "Out / In shows yesterday’s local shipments."), word("rounded")), mx, my);
        } else if (mx >= x && mx < x + width && my >= top && my < top + step) {
            if (mx < x + col.nameEnd()) SupplyTable.findHint(g, f, find, mx, my, x, top, col.nameEnd(), step);
            else g.renderComponentTooltip(f, List.of(word("rounded"), word("manage_floor")), mx, my);
        } else if (hover >= 0 || keys && focus >= first && focus < end) {
            int index = hover >= 0 ? hover : focus;
            g.renderComponentTooltip(f, describe(book, rows.get(index),waiting), hover >= 0 ? mx : x + col.cover(),
                    hover >= 0 ? my : top + step * (index - first + 1));
        }
    }
}

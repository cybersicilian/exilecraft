package com.cybersicilian.exile_commons.client;

import com.cybersicilian.exile.rules.sense.Figures;
import com.cybersicilian.exile_commons.economy.Coins;
import com.cybersicilian.exile_commons.economy.Market.Limit;
import com.cybersicilian.exile_commons.economy.trade.MarketDepth.Lot;
import com.cybersicilian.exile_commons.world.MarketNews.Line;
import com.cybersicilian.exile_commons.world.MarketNews.Row;
import com.cybersicilian.exile_commons.world.MarketNews.Venue;
import com.cybersicilian.exile_core.skills.Senses;
import com.cybersicilian.exile_core.ui.client.IconLine;
import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** One measured tooltip component. Each row is a separate way to trade, from the player's side. */
final class MarketTable implements IconLine.Piece {
    private static final int GAP = 9, PITCH = 12, BUY = 0x79C8C6, SELL = 0xA4CE82;
    private static final String DASH = "—";
    private record Offer(boolean buy, String[] cells) {}

    private final List<Offer> offers = new ArrayList<>();
    private final String title, detail, next, shift;
    private final String[] headers;
    private final int[] widths;
    private final int width;
    private final boolean cargo;

    MarketTable(Font font, List<Row> rows, int radius, int quantity, int nextSize, int page, int pages) {
        cargo = quantity > 0;
        String paging = pages == 1 ? "" : page + "/" + pages;
        shift = pages == 1 ? "" : tr(cargo ? "next" : "next_page");
        next = nextSize == quantity ? "" : tr("more", nextSize);
        if (cargo) {
            var town = rows.getFirst();
            title = tr("cargo", quantity);
            detail = tr("place", town.name(), distance(town)) + (paging.isEmpty() ? "" : "   " + paging);
            headers = new String[]{tr("trade"), tr("where"), tr("qty"), tr("total"), tr("rate"), tr("limit")};
            for (boolean buy : new boolean[]{true, false}) {
                for (var line : town.cargo()) if (buying(line) == buy) quote(line, buy);
            }
        } else {
            title = tr("news", radius);
            detail = paging;
            headers = new String[]{tr("town"), tr("blocks"), tr("trade"), tr("qty"), tr("price"), tr("lots")};
            for (Row row : rows) {
                if (row.book().buy() != null) lot(row, row.book().buy(), true);
                if (row.book().sell() != null) lot(row, row.book().sell(), false);
            }
        }
        widths = Arrays.stream(headers).mapToInt(font::width).toArray();
        for (Offer offer : offers) {
            for (int i = 0; i < widths.length; i++) widths[i] = Math.max(widths[i], font.width(offer.cells[i]));
        }
        // Constrain generated place names without truncating any of the price or quantity fields.
        if (!cargo) widths[0] = Math.min(widths[0], 86);
        int table = Arrays.stream(widths).sum() + GAP * (widths.length - 1);
        int controls = (next.isEmpty() ? 0 : font.width(tr("space") + " " + next)) + (shift.isEmpty() ? 0 : font.width("↑↓ " + shift) + 24);
        width = Math.max(table, Math.max(controls, font.width(title) + GAP + Math.min(144, font.width(detail))));
    }

    private static boolean buying(Line line) {
        return line.venue() == Venue.SHOP_BUY || line.venue() == Venue.TRAY_BUY;
    }

    private static String distance(Row row) {
        int precision = Senses.precision();
        return (Figures.exact(precision) ? "" : "≈") + Figures.read(row.distance(), 0, false, precision).replace(Figures.ISH, "");
    }

    private void lot(Row row, Lot lot, boolean buy) {
        boolean first = buy || row.book().buy() == null;
        offers.add(new Offer(buy, new String[]{first ? row.name() : "", first ? distance(row) : "",
                tr(buy ? "buy" : "sell"), String.valueOf(lot.units()), Coins.format(lot.price()), String.valueOf(lot.lots())}));
    }

    private void quote(Line line, boolean buy) {
        var q = line.fill().quote();
        String where = tr(switch (line.venue()) {
            case SHOP_BUY, SHOP_SELL -> "shop";
            case COUNTER -> "counter";
            case TRAY_BUY -> "tray";
            case STALL_SELL -> "stall";
        });
        String rate = line.fill().perLot() > 1 ? tr("bundle", Coins.format(q.first()), line.fill().perLot())
                : q.first() == q.last() ? Coins.format(q.first()) : tr("range", Coins.format(q.first()), Coins.format(q.last()));
        String limit = q.limit() == Limit.FILLED ? DASH
                : tr("limit." + q.limit().name().toLowerCase(Locale.ROOT), line.fill().perLot());
        offers.add(new Offer(buy, new String[]{tr(buy ? "buy" : "sell"), where, String.valueOf(q.units()),
                q.units() == 0 ? DASH : Coins.format(q.coins()), q.units() == 0 ? DASH : rate, limit}));
    }

    @Override public int width(Font font) { return width; }
    @Override public int height() { return (next.isEmpty() && shift.isEmpty() ? 29 : 44) + PITCH * offers.size(); }

    @Override public void draw(GuiGraphics g, Font font, int x, int y) {
        y -= 5;
        draw(g, font, title, x, y + 7, Dusk.GILT_HI);
        String right = fit(font, detail, width - font.width(title) - GAP);
        draw(g, font, right, x + width - font.width(right), y + 7, Dusk.TEXT);
        row(g, font, x, y + 20, headers, 0);
        int top = y + 32;
        boolean shade = true;
        for (Offer offer : offers) {
            if (shade) g.fill(x, top - 2, x + width, top + 9, 0x19C9A45A);
            row(g, font, x, top, offer.cells, offer.buy ? BUY : SELL);
            top += PITCH;
            shade = !shade;
        }
        if (next.isEmpty() && shift.isEmpty()) return;
        g.fill(x, top, x + width, top + 1, 0xFF000000 | Dusk.MARK);
        if (!next.isEmpty()) key(g, font, x, top + 5, tr("space"), next);
        if (!shift.isEmpty()) key(g, font, x + width - font.width("↑↓ " + shift) - 5, top + 5, "↑↓", shift);
    }

    private void row(GuiGraphics g, Font font, int x, int y, String[] cells, int tint) {
        int right = x + width;
        for (int i = 0; i < cells.length; i++) {
            boolean number = cargo ? i >= 2 && i <= 4 : i == 1 || i >= 3;
            String text = fit(font, cells[i], widths[i]);
            int color = tint == 0 ? Dusk.GILT : text.equals(DASH) ? Dusk.MUTED
                    : i == (cargo ? 0 : 2) ? tint : i == (cargo ? 3 : 4) ? 0xFFF6DD : Dusk.TEXT;
            int left = i == cells.length - 1 ? right - widths[i] : x;
            draw(g, font, text, left + (number ? widths[i] - font.width(text) : 0), y, color);
            x += widths[i] + GAP;
        }
    }

    private static void key(GuiGraphics g, Font font, int x, int y, String key, String label) {
        int size = font.width(key) + 5;
        g.fill(x, y - 1, x + size, y + 9, 0xFF000000 | Dusk.BUTTON_LIT);
        draw(g, font, key, x + 3, y, Dusk.GILT_HI);
        draw(g, font, label, x + size + font.width(" "), y, Dusk.TEXT);
    }

    private static void draw(GuiGraphics g, Font font, String text, int x, int y, int color) {
        g.drawString(font, text, x, y, 0xFF000000 | color, false);
    }

    private static String fit(Font font, String text, int width) {
        return font.width(text) <= width ? text : font.plainSubstrByWidth(text, width - font.width("…")) + "…";
    }

    private static String tr(String key, Object... args) {
        return Component.translatable("exile_commons.market." + key, args).getString();
    }
}
